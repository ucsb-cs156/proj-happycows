import { useState } from "react";
import { Alert, Button, Form } from "react-bootstrap";
import { useForm } from "react-hook-form";
import { useQueryClient } from "react-query";
import { useNavigate, useParams } from "react-router";
import { toast } from "react-toastify";
import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import ConsentBriefingView from "main/components/ConsentBriefings/ConsentBriefingView";
import { useBackend, useBackendMutation } from "main/utils/useBackend";
import { gamePlusKey } from "main/utils/playPageData";
import {
  MY_DECISIONS_URL,
  findDecision,
  useMyConsentDecisions,
} from "main/utils/consentDecisions";

const NAME_REQUIRED = "Type your full name to sign.";

// Asks a player whether the data from a game may be used for research, before
// they join it (see issue #444). Neither answer is chosen at the start, and
// either one leads to the same game.
export default function GameConsentBriefingPage() {
  const { gameId } = useParams();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  // Why the last answer was not recorded, if the briefing changed meanwhile
  const [changedMessage, setChangedMessage] = useState(null);
  const {
    register,
    handleSubmit,
    resetField,
    formState: { errors },
  } = useForm();

  const briefingKey = [`/api/game/consent-briefing?gameId=${gameId}`];
  const { data: briefing } = useBackend(briefingKey, {
    // Stryker disable next-line StringLiteral: Axios treats an empty method as GET too.
    method: "GET",
    url: "/api/game/consent-briefing",
    params: { gameId },
  });
  const { data: game } = useBackend([`/api/game?id=${gameId}`], {
    // Stryker disable next-line StringLiteral: Axios treats an empty method as GET too.
    method: "GET",
    url: "/api/game",
    params: { id: gameId },
  });
  const { data: decisions } = useMyConsentDecisions();
  const decision = findDecision(decisions, gameId, briefing?.id);
  const agreedField = register("agreed", { required: "Choose yes or no." });

  // Joining a game that the player is in already changes nothing.
  const join = useBackendMutation(
    () => ({ method: "POST", url: "/api/game/join", params: { gameId } }),
    {
      onSuccess: async () => {
        // so that the play page knows that the player is in the game
        await queryClient.invalidateQueries("/api/currentUser");
        // and does not ask again because of an old copy of the game, from
        // before its briefing was replaced
        queryClient.removeQueries(gamePlusKey(gameId));
        navigate(`/play/${gameId}`);
      },
    },
  );

  const decide = useBackendMutation(
    (answer) => ({
      method: "POST",
      url: "/api/consent-decisions",
      data: answer,
    }),
    {
      onSuccess: (saved) => {
        // so that the play page knows at once that the player has answered
        queryClient.setQueryData([MY_DECISIONS_URL], (old) => [saved, ...old]);
        join.mutate();
      },
      onError: (error) => {
        const { status, data } = error.response;
        if (status === 409) {
          // Show the new briefing, and ask again
          setChangedMessage(data.message);
          resetField("agreed");
          queryClient.invalidateQueries(briefingKey);
        } else {
          toast.error(data?.message ?? "Your decision could not be saved.");
        }
      },
    },
  );

  const onSubmit = ({ agreed, fullName }) => {
    setChangedMessage(null);
    decide.mutate({
      gameId: Number(gameId),
      consentBriefingId: briefing.id,
      agreed: agreed === "yes",
      fullName,
    });
  };

  return (
    <BasicLayout>
      <h1>Research consent{game && `: ${game.name}`}</h1>
      <ConsentBriefingView briefing={briefing} />
      {briefing && decisions && (
        <div className="my-4" data-testid="GameConsentBriefingPage-decision">
          {decision ? (
            <>
              <p>
                You answered <strong>{decision.agreed ? "yes" : "no"}</strong>{" "}
                on {new Date(decision.decidedAt).toLocaleDateString()}. You can
                change your decision at any time on your profile page: click
                your email address in the upper right corner.
              </p>
              <Button className="me-2" onClick={() => join.mutate()}>
                Go to the game
              </Button>
              <Button variant="secondary" onClick={() => navigate("/")}>
                Back to games
              </Button>
            </>
          ) : (
            <Form onSubmit={handleSubmit(onSubmit)} noValidate>
              <fieldset className="mb-3">
                <legend className="h5">
                  May the data from your play in this game be used for research?
                </legend>
                <Form.Check
                  type="radio"
                  id="consent-agreed-yes"
                  value="yes"
                  label="Yes, my data may be used for research."
                  isInvalid={Boolean(errors.agreed)}
                  {...agreedField}
                />
                <Form.Check
                  type="radio"
                  id="consent-agreed-no"
                  value="no"
                  label="No, my data may not be used for research."
                  isInvalid={Boolean(errors.agreed)}
                  {...agreedField}
                />
                {errors.agreed && (
                  <div className="invalid-feedback d-block">
                    {errors.agreed.message}
                  </div>
                )}
              </fieldset>
              <Form.Group className="mb-3" controlId="consent-fullName">
                <Form.Label>Your full name, as your signature</Form.Label>
                <Form.Control
                  autoComplete="name"
                  isInvalid={Boolean(errors.fullName)}
                  {...register("fullName", {
                    validate: (value) => value.trim() !== "" || NAME_REQUIRED,
                    maxLength: {
                      value: 255,
                      message:
                        "Your full name can have at most 255 characters.",
                    },
                  })}
                />
                <Form.Control.Feedback type="invalid">
                  {errors.fullName?.message}
                </Form.Control.Feedback>
              </Form.Group>
              <p>
                Either way, you join the game, and nothing in it is different.
                You can change your decision at any time on your profile page:
                click your email address in the upper right corner.
              </p>
              {changedMessage && (
                <Alert
                  variant="warning"
                  data-testid="GameConsentBriefingPage-changed"
                >
                  {changedMessage}
                </Alert>
              )}
              <Button className="me-2" type="submit">
                Submit
              </Button>
              <Button variant="secondary" onClick={() => navigate("/")}>
                Cancel
              </Button>
            </Form>
          )}
        </div>
      )}
    </BasicLayout>
  );
}

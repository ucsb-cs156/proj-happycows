import { useState } from "react";
import { Alert, Button, Form, Table } from "react-bootstrap";
import { useForm } from "react-hook-form";
import { useQuery, useQueryClient } from "react-query";
import { Link, useParams } from "react-router";
import axios from "axios";
import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import ConsentBriefingView from "main/components/ConsentBriefings/ConsentBriefingView";
import DownloadBriefing from "main/components/ConsentBriefings/DownloadBriefing";
import SignatureField from "main/components/ConsentDecisions/SignatureField";
import { useBackendMutation } from "main/utils/useBackend";
import {
  MY_DECISIONS_URL,
  briefingFileUrl,
  decisionsForGame,
  gameLabel,
  useMyConsentDecisions,
} from "main/utils/consentDecisions";

const dateAndTime = (instant) => new Date(instant).toLocaleString();

// Saves a new decision, and adds it to the player's list at once.
// Rows are only ever added, so the earlier decisions are kept.
function useSaveDecision({ onSaved, onError = () => {} }) {
  const queryClient = useQueryClient();
  const [message, setMessage] = useState(null);
  const save = useBackendMutation(
    (decision) => ({
      method: "POST",
      url: "/api/consent-decisions",
      data: decision,
    }),
    {
      onSuccess: (saved) => {
        queryClient.setQueryData([MY_DECISIONS_URL], (old) => [saved, ...old]);
        onSaved();
      },
      onError: (error) => {
        setMessage(
          error.response.data?.message ?? "Your decision could not be saved.",
        );
        onError();
      },
    },
  );
  const errorAlert = message && (
    <Alert variant="warning" data-testid="MyConsentDecisionPage-error">
      {message}
    </Alert>
  );
  return { save, errorAlert };
}

// A yes changes to a no about the same briefing. The backend always accepts
// that, also after the game was hidden or deleted.
function ChangeToNo({ decision, onSaved, onCancel }) {
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm();
  const { save, errorAlert } = useSaveDecision({ onSaved });

  const onSubmit = ({ fullName }) =>
    save.mutate({
      gameId: decision.gameId,
      consentBriefingId: decision.consentBriefing.id,
      agreed: false,
      fullName,
    });

  return (
    <Form
      className="mb-4"
      onSubmit={handleSubmit(onSubmit)}
      noValidate
      data-testid="MyConsentDecisionPage-change-to-no"
    >
      <h2 className="h4">Change your decision to no</h2>
      <p>
        If you change from yes to no, your data is left out of every later copy
        of the data, and researchers who have an older copy are asked to delete
        it. Results that were already published cannot be changed.
      </p>
      <p>Nothing in the game is different. To confirm, sign with your name.</p>
      <SignatureField register={register} errors={errors} />
      {errorAlert}
      <Button className="me-2" type="submit">
        Change my decision to no
      </Button>
      <Button variant="secondary" onClick={onCancel}>
        Cancel
      </Button>
    </Form>
  );
}

// A no changes to a yes about the briefing that the game has now, which may
// be newer than the one that the player said no to. The backend accepts that
// only while the game is not hidden, and the player may still join it.
function ChangeToYes({ gameId, answered, onSaved, onCancel }) {
  const queryClient = useQueryClient();
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm();
  const briefingKey = [`/api/game/consent-briefing?gameId=${gameId}`];
  // Not with useBackend: its error message would only say what went wrong
  const { data: briefing, isError } = useQuery(
    briefingKey,
    async () =>
      (await axios.get("/api/game/consent-briefing", { params: { gameId } }))
        .data,
    { retry: false },
  );
  // If the briefing was replaced or removed meanwhile, show what it is now
  const { save, errorAlert } = useSaveDecision({
    onSaved,
    onError: () => queryClient.invalidateQueries(briefingKey),
  });

  if (isError) {
    return (
      <div className="mb-4" data-testid="MyConsentDecisionPage-change-to-yes">
        <Alert variant="warning">
          You can&apos;t change to yes for this game now. You can say yes only
          while the game asks for a research decision, and while you may still
          join it.
        </Alert>
        <Button variant="secondary" onClick={onCancel}>
          Back
        </Button>
      </div>
    );
  }

  if (!briefing) {
    return null;
  }

  const onSubmit = ({ fullName }) =>
    save.mutate({
      gameId: Number(gameId),
      consentBriefingId: briefing.id,
      agreed: true,
      fullName,
    });

  return (
    <div className="mb-4" data-testid="MyConsentDecisionPage-change-to-yes">
      <h2 className="h4">The briefing for this game now</h2>
      <p>
        {briefing.id === answered.id
          ? "It is the same briefing that you said no to."
          : "It is not the briefing that you said no to. Read it before you decide."}
      </p>
      <ConsentBriefingView briefing={briefing} />
      <div className="mt-3">
        <DownloadBriefing url={briefingFileUrl(gameId, briefing.id)} />
      </div>
      <Form className="mt-3" onSubmit={handleSubmit(onSubmit)} noValidate>
        <p>
          To say yes, so that the data from your play in this game may be used
          for research as this briefing describes, sign with your name.
        </p>
        <SignatureField register={register} errors={errors} />
        {errorAlert}
        <Button className="me-2" type="submit">
          Change my decision to yes
        </Button>
        <Button variant="secondary" onClick={onCancel}>
          Cancel
        </Button>
      </Form>
    </div>
  );
}

function EarlierDecisions({ decisions }) {
  return (
    <section className="mt-4">
      <h2 className="h4">Your earlier decisions about this game</h2>
      <Table striped bordered responsive>
        <thead>
          <tr>
            <th>Date</th>
            <th>Decision</th>
            <th>Briefing</th>
            <th>Signature</th>
          </tr>
        </thead>
        <tbody>
          {decisions.map((decision) => (
            <tr key={decision.id}>
              <td>{dateAndTime(decision.decidedAt)}</td>
              <td>{decision.agreed ? "Yes" : "No"}</td>
              <td>{decision.consentBriefing.content.title}</td>
              <td>{decision.fullName}</td>
            </tr>
          ))}
        </tbody>
      </Table>
    </section>
  );
}

// A player's own record of their consent decision about one game, which they
// can print, and change (see issue #445). They reach it from the profile page.
export default function MyConsentDecisionPage() {
  const { gameId } = useParams();
  const { data: decisions } = useMyConsentDecisions();
  // "no" or "yes" while the player is changing their decision to it
  const [changingTo, setChangingTo] = useState(null);
  const [saved, setSaved] = useState(false);

  if (!decisions) {
    return <BasicLayout />;
  }

  const [current, ...earlier] = decisionsForGame(decisions, gameId);
  const backToProfile = (
    <Link className="d-print-none" to="/profile">
      Back to your profile
    </Link>
  );

  if (!current) {
    return (
      <BasicLayout>
        <h1>Research consent</h1>
        <p>You were not asked about this game.</p>
        {backToProfile}
      </BasicLayout>
    );
  }

  const change = (answer) => {
    setSaved(false);
    setChangingTo(answer);
  };
  const onSaved = () => {
    setChangingTo(null);
    setSaved(true);
  };
  const onCancel = () => setChangingTo(null);

  return (
    <BasicLayout>
      <h1>Research consent: {gameLabel(current)}</h1>
      {saved && (
        <Alert variant="success" className="d-print-none">
          Your new decision is saved.
        </Alert>
      )}
      <p data-testid="MyConsentDecisionPage-decision">
        Your decision:{" "}
        <strong>
          {current.agreed
            ? "Yes, your data may be used for research."
            : "No, your data may not be used for research."}
        </strong>
        <br />
        Signed &quot;{current.fullName}&quot; on{" "}
        {dateAndTime(current.decidedAt)}
      </p>
      {changingTo === null && (
        <div className="d-print-none mb-4">
          <Button className="me-2" onClick={() => window.print()}>
            Print or save
          </Button>
          {current.agreed ? (
            <Button variant="outline-primary" onClick={() => change("no")}>
              Change to no
            </Button>
          ) : current.gameName === null ? (
            <span>The game was deleted, so you can&apos;t change to yes.</span>
          ) : (
            <Button variant="outline-primary" onClick={() => change("yes")}>
              Change to yes
            </Button>
          )}
        </div>
      )}
      {changingTo === "no" && (
        <ChangeToNo decision={current} onSaved={onSaved} onCancel={onCancel} />
      )}
      {changingTo === "yes" ? (
        <ChangeToYes
          gameId={gameId}
          answered={current.consentBriefing}
          onSaved={onSaved}
          onCancel={onCancel}
        />
      ) : (
        <>
          <h2 className="h4">The briefing that you answered</h2>
          <ConsentBriefingView briefing={current.consentBriefing} />
          <div className="mt-3">
            <DownloadBriefing
              url={briefingFileUrl(gameId, current.consentBriefing.id)}
            />
          </div>
          {earlier.length > 0 && <EarlierDecisions decisions={earlier} />}
        </>
      )}
      <div className="mt-4">{backToProfile}</div>
    </BasicLayout>
  );
}

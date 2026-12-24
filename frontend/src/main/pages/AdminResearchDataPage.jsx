import React from "react";
import { Alert, Button, Form } from "react-bootstrap";
import { useForm } from "react-hook-form";
import { useParams } from "react-router";
import { toast } from "react-toastify";
import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import OurTable from "main/components/OurTable";
import { formatDateTime, formatPacificDate } from "main/utils/dateUtils";
import { useBackend } from "main/utils/useBackend";
import {
  useMakeResearchDataFile,
  usePlayersLeftOut,
  useResearchDataFiles,
} from "main/utils/researchData";

const players = (count) => `${count} ${count === 1 ? "player" : "players"}`;

const kindOf = (file) => (file.namesList ? "List of names" : "Research data");

const COLUMNS = [
  {
    Header: "Made",
    accessor: "madeAt",
    Cell: ({ value }) => formatDateTime(value),
  },
  { Header: "Kind", id: "kind", accessor: kindOf },
  { Header: "Made for", accessor: "madeFor" },
  { Header: "Made by", accessor: "madeBy" },
  {
    Header: "Use",
    id: "use",
    accessor: (file) =>
      file.testData ? "Test only, not for research" : "Research",
  },
  {
    Header: "Changed to no since",
    accessor: "playersWhoChangedToNo",
    Cell: ({ value }) => players(value),
  },
];

// Lets an admin download the data of the players who agreed, to give it to
// researchers, and shows which earlier files need replacing (see issue #447).
// The admin can also download the list of names and participant numbers, to
// link the players' homework to their data (#515). The backend decides
// whether a file can be made, and says why if it cannot.
export default function AdminResearchDataPage() {
  const { gameId } = useParams();
  const { data: gamePlus } = useBackend([`/api/game/plus?id=${gameId}`], {
    // Stryker disable next-line StringLiteral : GET is the default, so "" is an equivalent mutant
    method: "GET",
    url: "/api/game/plus",
    params: { id: gameId },
  });
  const { data: files } = useResearchDataFiles(gameId);
  const { data: leftOut } = usePlayersLeftOut(gameId);
  const makeFile = useMakeResearchDataFile(gameId);
  const {
    register,
    handleSubmit,
    reset,
    watch,
    formState: { errors },
  } = useForm({ defaultValues: { kind: "file" } });

  const game = gamePlus?.game;
  const filesToReplace = files.filter((file) => file.playersWhoChangedToNo > 0);

  const onSubmit = (data) =>
    makeFile.mutate(data, {
      onSuccess: ({ fileName }) => {
        toast(`Downloaded ${fileName}`);
        reset();
      },
    });

  return (
    <BasicLayout>
      <h1>Research data{game && `: ${game.name}`}</h1>
      <p>
        The file has the data of the players who agreed to the research, without
        their names. It does not show who said no, or who never answered.
      </p>
      <p>
        Each player in it has a participant number, which is the same in every
        file for this game. To link the homework of these players to their data,
        make the list of names and participant numbers. The list is only for
        admins: do not give it to the researchers, or to the instructor.
      </p>
      <p>
        You can make a file once the last date of the game
        {game && ` (${formatPacificDate(game.lastDate)})`} has passed and grades
        are final, so that no one's decision can affect their grade.
      </p>

      {leftOut > 0 && (
        <Alert variant="info" data-testid="AdminResearchDataPage-left-out">
          {players(leftOut)} agreed only to a test briefing. The file does not
          have their data, because this game has an approved briefing.
        </Alert>
      )}

      <h2>Make a file</h2>
      <Form onSubmit={handleSubmit(onSubmit)} noValidate className="mb-4">
        <Form.Group as="fieldset" className="mb-3">
          <Form.Label as="legend" className="fs-6">
            What do you want to make?
          </Form.Label>
          <Form.Check
            type="radio"
            id="research-data-kind-file"
            value="file"
            label="A file of research data, without names, for researchers (.zip)"
            {...register("kind")}
          />
          <Form.Check
            type="radio"
            id="research-data-kind-names"
            value="names"
            label="The list of names and participant numbers, only for admins, to link the homework (.csv)"
            {...register("kind")}
          />
        </Form.Group>
        <Form.Group className="mb-3" controlId="research-data-madeFor">
          <Form.Label>Who is this file for?</Form.Label>
          <Form.Control
            placeholder={
              watch("kind") === "names"
                ? "Such as your own name, or that of the admin who links the homework"
                : "Such as the name of the researcher, or of their team"
            }
            isInvalid={Boolean(errors.madeFor)}
            {...register("madeFor", {
              validate: (value) =>
                value.trim() !== "" || "Say who this file is for.",
              maxLength: {
                value: 255,
                message: "This can have at most 255 characters.",
              },
            })}
          />
          <Form.Control.Feedback type="invalid">
            {errors.madeFor?.message}
          </Form.Control.Feedback>
        </Form.Group>
        <Form.Group className="mb-3" controlId="research-data-gradesFinal">
          <Form.Check
            type="checkbox"
            label="The players in this game have been given their final grades."
            isInvalid={Boolean(errors.gradesFinal)}
            feedback={errors.gradesFinal?.message}
            feedbackType="invalid"
            {...register("gradesFinal", {
              required: "Confirm that grades are final.",
            })}
          />
        </Form.Group>
        {makeFile.isError && (
          <Alert variant="danger">{makeFile.error.message}</Alert>
        )}
        <Button type="submit" disabled={makeFile.isLoading}>
          {makeFile.isLoading ? "Making the file…" : "Make and download"}
        </Button>
      </Form>

      <h2>Files made so far</h2>
      {filesToReplace.length > 0 && (
        <Alert variant="warning" data-testid="AdminResearchDataPage-replace">
          <p>
            Some players changed their decision to no after these files were
            made. For each one, if you have not already done so, make a new one
            of the same kind for the same people, and ask them to delete the old
            one.
          </p>
          <ul className="mb-0">
            {filesToReplace.map((file) => (
              <li key={file.id}>
                {kindOf(file)} for {file.madeFor}, made{" "}
                {formatDateTime(file.madeAt)}:{" "}
                {players(file.playersWhoChangedToNo)}
              </li>
            ))}
          </ul>
        </Alert>
      )}
      {files.length > 0 ? (
        <OurTable
          data={files}
          columns={COLUMNS}
          testid="AdminResearchDataPage-files"
        />
      ) : (
        <p>No files have been made for this game.</p>
      )}
    </BasicLayout>
  );
}

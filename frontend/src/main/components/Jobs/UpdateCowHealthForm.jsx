import { Button, Form } from "react-bootstrap";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { useJobGames } from "main/utils/jobGames";
import GameSelect from "main/components/Game/GameSelect";

function UpdateCowHealthForm({
  submitAction,
  testid = "UpdateCowHealthForm",
  ownGamesOnly = false,
}) {
  // Stryker restore all

  const games = useJobGames(ownGamesOnly);

  const allGameProp = { id: 0, name: "All Games" };

  const game = ownGamesOnly ? games : [allGameProp, ...games];

  const [selectedGame, setSelectedGame] = useState(null);
  const [selectedGameName, setSelectedGameName] = useState(null);

  const { handleSubmit } = useForm();

  const handleGameSelection = (id, name) => {
    setSelectedGame(id);
    setSelectedGameName(name);
  };

  const onSubmit = () => {
    const params = { selectedGame, selectedGameName };
    submitAction(params);
  };

  if (game.length === 0) {
    return <div>There are no games on which to run this job.</div>;
  }

  if (selectedGame === null) {
    setSelectedGame(game[0].id);
    setSelectedGameName(game[0].name);
  }

  return (
    <Form onSubmit={handleSubmit(onSubmit)}>
      <Form.Group className="mb-3">
        <Form.Text htmlFor="description">
          {ownGamesOnly
            ? "Update the cows' health in one of your games."
            : "Updated the cows' health in a single or all games."}
        </Form.Text>
      </Form.Group>

      <GameSelect
        game={game}
        selectedGame={selectedGame}
        handleGameSelection={handleGameSelection}
        testid={testid}
      />

      <Button type="submit" data-testid="UpdateCowHealthForm-Submit-Button">
        Update
      </Button>
    </Form>
  );
}

export default UpdateCowHealthForm;

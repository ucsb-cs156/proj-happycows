import { useBackend } from "main/utils/useBackend";

// The games that a job can be run on. An admin can use every game, and an
// instructor only their own (#439): the backend refuses any other game. In the
// instructor view, an admin gets only their own too (#500).
export function useJobGames(ownGamesOnly) {
  const url = ownGamesOnly ? "/api/game/managedplus" : "/api/game/all";
  const params = ownGamesOnly ? { ownOnly: true } : {};

  const { data } = useBackend([url, params], { url, params }, []);

  return ownGamesOnly ? data.map((gamePlus) => gamePlus.game) : data;
}

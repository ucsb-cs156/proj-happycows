import { useBackend, useBackendMutation } from "main/utils/useBackend";

// A consent briefing is attached to no game, or to one (see issue #503). While
// it is attached, it cannot be edited or deleted, and `locked` is true.

export const WHY_LOCKED =
  "This briefing is attached to a game, so it cannot be edited or deleted. That way, it stays the same as what the players of the game read. To change it, or to use it in another game, duplicate it.";

/** Whether a briefing is only for testing, or approved, and with which reference. */
export const describeStatus = ({ betaTestMode, protocolReference }) =>
  betaTestMode ? "Beta testing" : `Approved (${protocolReference})`;

/**
 * Returns a function that finds a game by its id. It returns undefined while
 * the games are loading, and null if there is no such game.
 */
export function useFindGame() {
  // Stryker disable all : axios uses GET by default, and the key only matters for caching
  const { data: games } = useBackend(["/api/game/all"], {
    method: "GET",
    url: "/api/game/all",
  });
  // Stryker restore all

  return (gameId) =>
    games && (games.find((game) => game.id === gameId) ?? null);
}

/**
 * Returns a function that says which game a briefing is attached to, and
 * whether it is the active one: the one that players are asked about now.
 */
export function useDescribeGame() {
  const findGame = useFindGame();

  return ({ id, gameId }) => {
    if (gameId == null) {
      return "None";
    }
    const game = findGame(gameId);
    if (game === undefined) {
      return ""; // still loading
    }
    if (!game) {
      return `Game ${gameId} (deleted)`;
    }
    return `${game.name} (${game.consentBriefingId === id ? "active" : "not active"})`;
  };
}

/**
 * The briefing that was attached to this game last, if there is one. If the game
 * has stopped asking, this is the one that it can ask about again.
 */
export const findNewestOfGame = (briefings, gameId) =>
  briefings
    .filter((briefing) => briefing.gameId != null && briefing.gameId === gameId)
    .sort((a, b) => new Date(b.attachedAt) - new Date(a.attachedAt))[0];

const approvalUrl = (id) => `/api/consent-briefings/${id}/approve`;
const briefingKey = (id) => [`/api/consent-briefings/${id}`];

/** For mutate({ protocolReference }). It also corrects the reference of an approved briefing. */
export const useApproveBriefing = (id) =>
  useBackendMutation(
    ({ protocolReference }) => ({
      method: "POST",
      url: approvalUrl(id),
      data: { protocolReference },
    }),
    {},
    briefingKey(id),
  );

/** For mutate(). The briefing is in beta test mode again. */
export const useWithdrawApproval = (id) =>
  useBackendMutation(
    () => ({ method: "DELETE", url: approvalUrl(id) }),
    {},
    briefingKey(id),
  );

const GAME_BRIEFINGS_URL = "/api/game/consent-briefings";

/** A game's briefings, and who has decided about them, but not what they decided (see issue #506). */
export const useGameBriefings = (gameId) =>
  useBackend([GAME_BRIEFINGS_URL, gameId], {
    // Stryker disable next-line StringLiteral: Axios defaults an empty method to GET.
    method: "GET",
    url: GAME_BRIEFINGS_URL,
    params: { gameId },
  });

const useChangeGameBriefings = (gameId, method, path) =>
  useBackendMutation(
    (params) => ({
      method,
      url: `${GAME_BRIEFINGS_URL}${path}`,
      params: { gameId, ...params },
    }),
    {},
    [GAME_BRIEFINGS_URL, gameId],
  );

/** For mutate({ briefingId }). It is refused once a player has decided about the briefing. */
export const useDetachBriefing = (gameId) =>
  useChangeGameBriefings(gameId, "DELETE", "");

/** For mutate(). Players are no longer asked, and the briefings stay with the game. */
export const useStopAsking = (gameId) =>
  useChangeGameBriefings(gameId, "PUT", "/stop");

/** For mutate(). Players are asked about the game's newest briefing again. */
export const useAskAgain = (gameId) =>
  useChangeGameBriefings(gameId, "PUT", "/ask");

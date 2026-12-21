import { useBackend } from "main/utils/useBackend";

export const MY_DECISIONS_URL = "/api/consent-decisions/mine";

// The current user's own consent decisions, newest first (see issue #443).
// Each has the full briefing that the player answered. Nobody else's
// decisions can be loaded.
// - enabled: false to wait, for example until it is known that a game asks
export function useMyConsentDecisions({ enabled = true } = {}) {
  return useBackend(
    [MY_DECISIONS_URL],
    // Stryker disable next-line StringLiteral: Axios treats an empty method as GET too.
    { method: "GET", url: MY_DECISIONS_URL },
    undefined,
    { enabled },
  );
}

// The player's newest decision about this briefing in this game, or
// undefined if they have not answered it.
export function findDecision(decisions, gameId, briefingId) {
  return decisions?.find(
    (decision) =>
      decision.gameId === Number(gameId) &&
      decision.consentBriefing?.id === briefingId,
  );
}

// The player's decisions about one game, newest first. The first one counts.
export function decisionsForGame(decisions, gameId) {
  return decisions.filter((decision) => decision.gameId === Number(gameId));
}

// The newest decision about each game, newest first
export function newestDecisionPerGame(decisions) {
  const games = new Set();
  return decisions.filter((decision) => {
    const isNewest = !games.has(decision.gameId);
    games.add(decision.gameId);
    return isNewest;
  });
}

// The name of the game that a decision is about, also after it was deleted
export function gameLabel(decision) {
  return decision.gameName ?? `A deleted game (id ${decision.gameId})`;
}

// Where a player downloads a briefing that they were asked about in a game
export function briefingFileUrl(gameId, briefingId) {
  return `/api/consent-decisions/briefing-file?gameId=${gameId}&consentBriefingId=${briefingId}`;
}

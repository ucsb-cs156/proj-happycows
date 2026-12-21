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

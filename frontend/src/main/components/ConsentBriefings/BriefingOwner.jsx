import Owner from "main/components/Owners/Owner";
import { useFindGame } from "main/utils/consentBriefings";

/**
 * The owner of a consent briefing, for admins (see issue #508). A briefing in a
 * game has the owner of the game, so only a briefing in no game, or whose game
 * was deleted, has a button to change it.
 */
export default function BriefingOwner({ briefing }) {
  const findGame = useFindGame();
  const game = briefing.gameId == null ? null : findGame(briefing.gameId);

  if (game === undefined) {
    return null; // until it is known whether there is a button
  }
  return (
    <Owner
      kind="briefing"
      id={briefing.id}
      name={briefing.content?.title || `briefing ${briefing.id}`}
      ownerOf={game?.name}
    />
  );
}

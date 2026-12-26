import { Alert, Button } from "react-bootstrap";
import { useParams, Link } from "react-router";
import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import BriefingOfGame from "main/components/ConsentBriefings/BriefingOfGame";
import {
  useAskAgain,
  useDetachBriefing,
  useGameBriefings,
  useStopAsking,
} from "main/utils/consentBriefings";
import { useViewPath } from "main/utils/instructorView";

// What detaching a briefing does. The active one is always the first.
const confirmDetach = (briefing, briefings) => {
  const before = briefings[1];
  const effect = before
    ? ` The game will ask about "${before.title}" again.`
    : " The game will have no consent briefing, so players won't be asked.";
  return window.confirm(
    `Detach "${briefing.title}" from this game?${briefing.active ? effect : ""} You can then edit it, delete it, or use it in a game again.`,
  );
};

/**
 * The consent briefings of a game, for its instructor and for admins (see issue
 * #506): which one is active, and who has decided about each. Nobody can see
 * here what a player decided.
 */
export default function AdminGameConsentBriefingsPage() {
  const { gameId } = useParams();
  const { data } = useGameBriefings(gameId);
  const viewPath = useViewPath();
  const stopAsking = useStopAsking(gameId);
  const askAgain = useAskAgain(gameId);
  const detach = useDetachBriefing(gameId);
  const saving = stopAsking.isLoading || askAgain.isLoading || detach.isLoading;

  if (!data) {
    return (
      <BasicLayout>
        <h1>Consent briefings</h1>
      </BasicLayout>
    );
  }

  const { gameName, briefings, notDecided } = data;
  const newest = briefings[0];

  return (
    <BasicLayout>
      <h1>Consent briefings: {gameName}</h1>
      <p>
        Here you can see which players have decided about a briefing, but not
        what they decided.
      </p>
      {!newest && (
        <p>
          This game has no consent briefing. To choose one,{" "}
          <Link to={viewPath(`/admin/editgame/${gameId}`)}>edit the game</Link>.
        </p>
      )}
      {newest?.active && (
        <Alert variant="info">
          <p>
            Players have to say yes or no to &ldquo;{newest.title}&rdquo; before
            they can play. If you stop asking, they can play without deciding,
            and you can ask again later.
          </p>
          <Button
            size="sm"
            disabled={saving}
            onClick={() => stopAsking.mutate()}
          >
            Stop asking
          </Button>
        </Alert>
      )}
      {newest && !newest.active && (
        <Alert variant="warning">
          <p>
            This game has stopped asking, so it has no active briefing. If you
            ask again, players have to say yes or no to &ldquo;{newest.title}
            &rdquo; before they can play, except those who have already done so.
          </p>
          <Button size="sm" disabled={saving} onClick={() => askAgain.mutate()}>
            Ask again
          </Button>
        </Alert>
      )}
      {briefings.map((briefing) => (
        <BriefingOfGame
          key={briefing.id}
          briefing={briefing}
          notDecided={notDecided}
          disabled={saving}
          onDetach={() =>
            confirmDetach(briefing, briefings) &&
            detach.mutate({ briefingId: briefing.id })
          }
        />
      ))}
    </BasicLayout>
  );
}

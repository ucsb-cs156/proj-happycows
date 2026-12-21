import React, { useEffect, useState } from "react";
import { Container } from "react-bootstrap";
import { Navigate, useParams } from "react-router";
import { useQueryClient } from "react-query";
import { toast } from "react-toastify";

import BuyCowsModal from "main/components/Game/BuyCowsModal";
import PlayPageLayout from "main/components/Game/PlayPageLayout";
import SellHerdsModal from "main/components/Game/SellHerdsModal";
import { useBackendMutation } from "main/utils/useBackend";
import {
  findDecision,
  useMyConsentDecisions,
} from "main/utils/consentDecisions";
import { hasRole, useCurrentUser } from "main/utils/currentUser";
import {
  useFarmer,
  useGameForPlayPage,
  useHerds,
} from "main/utils/playPageData";

// The logged-in user's own farm. Everything that an admin also sees in the
// read-only view is in PlayPageLayout, and the requests are in playPageData.
export default function PlayPage() {
  const { gameId } = useParams();
  const queryClient = useQueryClient();
  const { data: currentUser } = useCurrentUser();
  // Which window is open: "buy", "sell", or null for neither.
  const [openWindow, setOpenWindow] = useState(null);
  const [numCows, setNumCows] = useState(1);

  const closeModal = () => {
    setOpenWindow(null);
  };

  const { gamePlus, currentAnnouncements } = useGameForPlayPage({ gameId });
  const {
    data: farmer,
    error: farmerError,
    queryKey: farmerQueryKey,
  } = useFarmer({ gameId });

  // Records a play-page-view activity row (see issue #291). The backend
  // silently no-ops unless this game is linked to a course and the current
  // user's email matches a student on that course's roster, so it's safe to
  // fire on every navigation here without checking eligibility client-side.
  // Only PlayPage does this - AdminViewPlayPage (an admin emulating a
  // farmer's view) must not count as a visit.
  // Stryker disable all: a background tracking call with no observable UI
  // outcome to assert on.
  const objectToAxiosParamsPageView = () => ({
    url: "/api/farmeractivity/pageview",
    method: "POST",
    params: {
      gameId: gameId,
    },
  });

  const mutationPageView = useBackendMutation(objectToAxiosParamsPageView);

  useEffect(() => {
    if (gameId) {
      mutationPageView.mutate();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameId]);
  // Stryker restore all

  const gamePlusExists = !(typeof gamePlus == "undefined");
  let gameforuser;
  let matched;

  if (gamePlusExists) {
    gameforuser = currentUser.root.user.game;
    matched = gameforuser.some((com) => com.id === gamePlus.game.id);
  }

  const farmerErrorResponse = farmerError?.response ?? {};
  const farmerErrorData = farmerErrorResponse.data ?? {};
  const deniedAccess =
    farmerErrorResponse.status === 403 &&
    farmerErrorData.type === "NotEnrolledInCourseAssociatedWithGameException";
  const allowed =
    gamePlusExists && matched && !gamePlus.game.hidden && !deniedAccess;
  const notallowed = gamePlusExists && !matched && !deniedAccess;
  const hidden = gamePlusExists && gamePlus.game.hidden;

  const herds = useHerds({ gameId, enabled: Boolean(allowed && farmer) });

  // A player in a game with a consent briefing that they have not answered,
  // such as one attached or replaced after they joined, is asked first (#444).
  const briefingId = gamePlus?.game?.consentBriefingId;
  const { data: decisions } = useMyConsentDecisions({
    enabled: allowed && briefingId != null,
  });
  const mustDecide =
    allowed &&
    briefingId != null &&
    decisions !== undefined &&
    !findDecision(decisions, gameId, briefingId);

  const refreshHerds = () => queryClient.invalidateQueries(herds.queryKey);

  // Stryker disable all
  const objectToAxiosParamsBuy = ({ farmer, numCows }) => ({
    url: "/api/farmer/buy",
    method: "PUT",
    data: farmer,
    params: {
      gameId: gameId,
      numCows: numCows,
    },
  });
  // Stryker restore all

  const onSuccessBuy = (_farmer, { numCows }) => {
    const cowWord = Number(numCows) === 1 ? "cow" : "cows";
    toast.success(`You bought ${numCows} ${cowWord}!`);
    refreshHerds();
  };

  // Stryker disable all
  const mutationbuy = useBackendMutation(
    objectToAxiosParamsBuy,
    { onSuccess: onSuccessBuy },
    farmerQueryKey,
  );
  // Stryker restore all

  const onBuy = (farmer, numCows) => {
    mutationbuy.mutate({ farmer, numCows });
  };

  // Stryker disable all
  // herdCounts maps each herd id to the number of cows to sell from it.
  const objectToAxiosParamsSell = (herdCounts) => ({
    url: "/api/farmer/sell",
    method: "PUT",
    data: herdCounts,
    params: {
      gameId: gameId,
    },
  });
  // Stryker restore all

  // Stryker disable all
  const mutationsell = useBackendMutation(
    objectToAxiosParamsSell,
    { onSuccess: refreshHerds },
    farmerQueryKey,
  );
  // Stryker restore all

  const onSell = (herdCounts) => {
    mutationsell.mutate(herdCounts);
  };

  if (mustDecide) {
    return <Navigate to={`/game/${gameId}/consent-briefing`} replace />;
  }

  return (
    <PlayPageLayout
      testid="playpage"
      gameId={gameId}
      currentUser={currentUser}
      gamePlus={gamePlus}
      currentAnnouncements={currentAnnouncements}
      farmer={farmer}
      herds={herds}
      showFarm={allowed}
      showChat={
        hasRole(currentUser, "ROLE_ADMIN") ||
        (allowed && gamePlus.game.showChat)
      }
      onBuyClick={() => setOpenWindow("buy")}
      onSellClick={() => setOpenWindow("sell")}
      banner={
        <Container>
          {!gamePlus && <h1>This game does not exist!</h1>}
          {deniedAccess && (
            <h1>
              You do not currently have access to this Game. Please contact your
              instructor if you think this is an error
            </h1>
          )}
          {notallowed && <h1>You have yet to join this game!</h1>}
          {hidden && (
            <h1>This game has been hidden by the site administrator.</h1>
          )}
        </Container>
      }
    >
      <BuyCowsModal
        number={numCows}
        setNumber={setNumCows}
        farmer={farmer}
        game={gamePlus?.game}
        isOpen={openWindow === "buy"}
        onClose={closeModal}
        onBuy={onBuy}
      />
      <SellHerdsModal
        isOpen={openWindow === "sell"}
        onClose={closeModal}
        herds={herds.data}
        game={gamePlus?.game}
        onSell={onSell}
      />
    </PlayPageLayout>
  );
}

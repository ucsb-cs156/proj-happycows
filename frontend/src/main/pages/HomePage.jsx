import { useState, useEffect } from "react";
import { Card, Container, Row, Col } from "react-bootstrap";
import { useNavigate } from "react-router";

import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import GameList from "main/components/Game/GameList";
import { useBackend, useBackendMutation } from "main/utils/useBackend";
import { useCurrentUser, hasRole } from "main/utils/currentUser";
import {
  filterGameJoinedAndNotHidden,
  filterGameNotJoinedAndNotHidden,
} from "main/utils/gameUtils";
import getBackgroundImage from "main/components/Utils/HomePageBackground";

import "./HomePage.css";

export default function HomePage({ hour = null }) {
  // Stryker disable next-line all: it is acceptable to exclude useState calls from mutation testing
  const [gameJoined, setGameJoined] = useState([]);
  const { data: currentUser } = useCurrentUser();

  // Stryker disable all : it is acceptable to exclude useBackend calls from mutation testing
  const { data: game } = useBackend(
    ["/api/game/all"],
    { url: "/api/game/all" },
    [],
  );

  const { data: myCourseIds } = useBackend(
    ["/api/game/mycourses"],
    { url: "/api/game/mycourses" },
    [],
  );
  // Stryker restore all

  const isAdmin = hasRole(currentUser, "ROLE_ADMIN");

  const objectToAxiosParams = (newGameId) => ({
    url: "/api/game/join",
    method: "POST",
    params: {
      gameId: newGameId,
    },
  });

  // Stryker disable all : it is acceptable to exclude useBackendMutation calls from mutation testing
  const mutation = useBackendMutation(objectToAxiosParams, {}, [
    "/api/currentUser",
  ]);
  // Stryker restore all

  // Stryker disable all : TODO: restructure this code to avoid the need for this disable
  useEffect(() => {
    if (currentUser?.root?.user?.game) {
      setGameJoined(
        filterGameJoinedAndNotHidden(
          game,
          currentUser.root.user.game,
          myCourseIds,
          isAdmin,
        ),
      );
    }
  }, [game, currentUser, myCourseIds, isAdmin]);

  const firstName = currentUser?.root?.user?.givenName || "";
  const time = hour === null ? new Date().getHours() : hour;
  const Background = getBackgroundImage(time);

  // Stryker restore all

  let navigate = useNavigate();
  const visitButtonClick = (id) => {
    navigate("/play/" + id);
  };

  // A game with a consent briefing asks first (#444)
  const joinButtonClick = (id) => {
    if (game.find((g) => g.id === id).consentBriefingId != null) {
      navigate(`/game/${id}/consent-briefing`);
    } else {
      mutation.mutate(id);
    }
  };

  //create a list of game that the user hasn't joined for use in the "Join A New Game" list.
  const gameNotJoinedList = filterGameNotJoinedAndNotHidden(
    game,
    gameJoined,
    myCourseIds,
    isAdmin,
  );

  return (
    <div
      data-testid={"HomePage-main-div"}
      style={{ backgroundSize: "cover", backgroundImage: `url(${Background})` }}
    >
      <BasicLayout>
        <Card data-testid={"HomePage-intro-card"} className="woodentitle">
          <div className="text-center border-0 my-3">
            <h1 data-testid="homePage-title" className="animate-charcter">
              Howdy Farmer {firstName}
            </h1>
          </div>
        </Card>
        <Container>
          <Row>
            <Col sm>
              <GameList
                commonList={gameNotJoinedList}
                title="Join A New Game"
                buttonText={"Join"}
                buttonLink={joinButtonClick}
              />
            </Col>

            <Col sm>
              <GameList
                commonList={gameJoined}
                title="Visit A Game"
                buttonText={"Visit"}
                buttonLink={visitButtonClick}
              />
            </Col>
          </Row>
        </Container>
      </BasicLayout>
    </div>
  );
}

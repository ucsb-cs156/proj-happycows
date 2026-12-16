import React from "react";
import { useParams } from "react-router";
import { Card } from "react-bootstrap";
import PlayPageLayout from "main/components/Game/PlayPageLayout";
import { useCurrentUser } from "main/utils/currentUser";
import {
  useFarmer,
  useGameForPlayPage,
  useHerds,
} from "main/utils/playPageData";

// Shows an admin what one farmer sees on their play page, without being able
// to buy or sell. See PlayPageLayout for everything that both pages share.
const AdminViewPlayPage = () => {
  const { userId, gameId } = useParams();
  const { data: currentUser } = useCurrentUser();

  const { gamePlus, currentAnnouncements } = useGameForPlayPage({ gameId });
  const { data: farmer } = useFarmer({ gameId, userId });
  // The herds are only requested once the farmer has loaded, so a farmer who
  // does not exist gives one error message, not two.
  const herds = useHerds({ gameId, userId, enabled: Boolean(farmer) });

  const bannerStyle = {
    background: "#f0f0f0",
    padding: "10px",
    textAlign: "center",
  };

  const visiting_user = farmer?.username;
  const visiting_game = gamePlus?.game.name;
  // Stryker disable all
  const admin_name = currentUser?.root ? currentUser?.root?.user?.fullName : "";
  // Stryker restore all

  return (
    <PlayPageLayout
      testid="adminviewplaypage"
      gameId={gameId}
      currentUser={currentUser}
      gamePlus={gamePlus}
      currentAnnouncements={currentAnnouncements}
      farmer={farmer}
      herds={herds}
      showFarm={true}
      showChat={true}
      readOnly={true}
      banner={
        <Card
          style={bannerStyle}
          data-testid="adminviewplaypage-read-only-banner"
        >
          <Card.Body>
            <Card.Title>
              This is a Admin Feature for <strong>{admin_name}</strong>
              <br />
              Visiting Farmer <strong>{visiting_user}</strong>'s Play Page for
              game <strong>{visiting_game}</strong> in Read Only Mode.
            </Card.Title>
          </Card.Body>
        </Card>
      }
    />
  );
};

export default AdminViewPlayPage;

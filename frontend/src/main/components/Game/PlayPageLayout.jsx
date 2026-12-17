import React, { useState } from "react";
import { Button, Card, Col, Container, Row } from "react-bootstrap";

import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import ChatPanel from "main/components/Chat/ChatPanel";
import FarmStats from "main/components/Game/FarmStats";
import GameOverview from "main/components/Game/GameOverview";
import GamePlay from "main/components/Game/GamePlay";
import HerdList from "main/components/Game/HerdList";
import ManageCows from "main/components/Game/ManageCows";
import Profits from "main/components/Game/Profits";
import {
  getPlayPageBackground,
  PLAY_PAGE_GRASS_GREEN,
} from "main/utils/playPageBackgroundUtils";
import useMediaQuery from "main/utils/useMediaQuery";

// Bootstrap's lg breakpoint, where the three cards are first side by side
const WIDE_SCREEN = "(min-width: 992px)";

const chatButtonStyle = {
  width: "60px",
  height: "60px",
  borderRadius: "25%",
  backgroundColor: "lightblue",
  color: "black",
  position: "fixed",
  bottom: "30px",
  right: "30px",
};

const chatContainerStyle = {
  width: "550px",
  position: "fixed",
  bottom: "100px",
  right: "20px",
};

const emojiStyle = {
  fontFamily: "Arial, sans-serif",
  fontSize: "30px",
};

/**
 * Everything that a farmer sees on their play page. PlayPage uses it for the
 * farmer, and AdminViewPlayPage uses it to show an admin the same thing, so a
 * change made here appears on both pages.
 *
 * Each part of the farm is in a Col of its own, so it can be placed
 * independently of the others. On a phone they are in one column. From md
 * (768px) up, Manage Cows and Farm Stats are side by side, with Profits below
 * them. From lg (992px) up, all three are side by side.
 *
 * From lg up, the chat is a window that a round button opens and closes. On a
 * narrower screen there is no room for that, so the chat is a card below all
 * of the others, and is always open.
 *
 * - readOnly: show the farm without the buttons to buy and sell
 * - banner: shown above the farm, for messages that only one page has
 * - showFarm: false when the user may not see this farm
 * - showChat: whether to offer the chat
 * - herds: the result of useHerds
 * - onBuyClick, onSellClick: not needed when readOnly is true
 * - children: for the buy and sell windows
 */
export default function PlayPageLayout({
  testid,
  gameId,
  currentUser,
  gamePlus,
  currentAnnouncements,
  farmer,
  herds,
  banner,
  showFarm,
  showChat,
  readOnly = false,
  onBuyClick,
  onSellClick,
  children,
}) {
  const [isChatOpen, setIsChatOpen] = useState(false);
  const isWideScreen = useMediaQuery(WIDE_SCREEN);

  const toggleChatWindow = () => {
    setIsChatOpen((prevState) => !prevState);
  };

  return (
    <div
      style={{
        // The picture keeps its size at the top of the page; as the herd list
        // grows, the page below it is filled with the same green as the grass
        // at the bottom of the picture instead of zooming the picture in.
        backgroundColor: PLAY_PAGE_GRASS_GREEN,
        backgroundImage: `url(${getPlayPageBackground(farmer?.cowHealth)})`,
        backgroundSize: "100%", // full width, height keeps the picture's shape
        backgroundRepeat: "no-repeat",
        backgroundPosition: "center top",
        minHeight: "100vh",
      }}
      data-testid={`${testid}-div`}
    >
      <BasicLayout>
        {banner}
        <Container>
          <Row className="gx-3 gx-lg-0" data-testid={`${testid}-sections`}>
            {showFarm && !!currentUser && (
              <Col xs={12}>
                <GamePlay currentUser={currentUser} />
              </Col>
            )}

            {showFarm && !!gamePlus && (
              <Col xs={12} className="mb-4">
                <GameOverview
                  gamePlus={gamePlus}
                  currentUser={currentUser}
                  currentAnnouncements={currentAnnouncements}
                  emulatingStudentView={readOnly}
                />
              </Col>
            )}

            {showFarm && !!farmer && !!gamePlus && (
              <>
                <Col xs={12} md={6} lg={4} className="mb-3">
                  <ManageCows
                    farmer={farmer}
                    game={gamePlus.game}
                    readOnly={readOnly}
                    onBuyClick={onBuyClick}
                    onSellClick={onSellClick}
                  />
                </Col>
                <Col xs={12} md={6} lg={4} className="mb-3">
                  <FarmStats farmer={farmer} />
                </Col>
                <Col xs={12} lg={4} className="mb-3">
                  <Profits />
                </Col>
                {children}
              </>
            )}

            {showFarm && !!farmer && (
              <Col xs={12}>
                <HerdList
                  herds={herds.data}
                  isLoading={herds.isLoading}
                  isError={herds.isError}
                  onRetry={herds.refetch}
                />
              </Col>
            )}

            {showChat && !isWideScreen && (
              <Col xs={12}>
                <Card className="mb-3" data-testid={`${testid}-chat-card`}>
                  <Card.Header as="h5" className="woodenboardtable">
                    Chat
                  </Card.Header>
                  <Card.Body className="p-2">
                    <ChatPanel gameId={gameId} />
                  </Card.Body>
                </Card>
              </Col>
            )}
          </Row>
        </Container>
      </BasicLayout>

      {showChat && isWideScreen && (
        <div style={chatContainerStyle} data-testid={`${testid}-chat-div`}>
          {isChatOpen && <ChatPanel gameId={gameId} />}
          <Button
            style={chatButtonStyle}
            onClick={toggleChatWindow}
            data-testid={`${testid}-chat-toggle`}
          >
            {isChatOpen ? (
              <span style={emojiStyle} data-testid="close-icon">
                ❌
              </span>
            ) : (
              <span style={emojiStyle} data-testid="message-icon">
                💬
              </span>
            )}
          </Button>
        </div>
      )}
    </div>
  );
}

import React, { useState } from "react";
import { Button, CardGroup, Container } from "react-bootstrap";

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
 * - readOnly: show the farm without the buttons to buy and sell
 * - banner: shown above the farm, for messages that only one page has
 * - showFarm: false when the user may not see this farm
 * - showChat: whether to offer the chat window
 * - herds: the result of useHerds
 * - onBuyClick, onSellClick: not needed when readOnly is true
 * - children: shown next to the farm, for the buy and sell windows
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
          {showFarm && !!currentUser && <GamePlay currentUser={currentUser} />}

          {showFarm && !!gamePlus && (
            <GameOverview
              gamePlus={gamePlus}
              currentUser={currentUser}
              currentAnnouncements={currentAnnouncements}
              emulatingStudentView={readOnly}
            />
          )}

          <br />

          {showFarm && !!farmer && !!gamePlus && (
            <CardGroup data-testid={`${testid}-card-group`}>
              <ManageCows
                farmer={farmer}
                game={gamePlus.game}
                readOnly={readOnly}
                onBuyClick={onBuyClick}
                onSellClick={onSellClick}
              />
              <FarmStats farmer={farmer} />
              <Profits />
              {children}
            </CardGroup>
          )}
          {showFarm && !!farmer && (
            <HerdList
              herds={herds.data}
              isLoading={herds.isLoading}
              isError={herds.isError}
              onRetry={herds.refetch}
            />
          )}
        </Container>
      </BasicLayout>

      {showChat && (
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

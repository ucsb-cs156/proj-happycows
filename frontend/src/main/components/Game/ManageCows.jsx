import React, { useState } from "react";
import { Card, Button, Row, Col } from "react-bootstrap";

import useMediaQuery from "main/utils/useMediaQuery";

// Bootstrap's md breakpoint. Below it the cards are in one column, so a tall
// card pushes the rest of the page down (see PlayPageLayout).
const WIDE_SCREEN = "(min-width: 768px)";

// One line of the list: the label on the left, the value on the right, so
// that each value is easy to find (#459). The value stays on one line; the
// label has the rest of the room.
const Fact = ({ label, value, testid }) => (
  <div className="d-flex justify-content-between gap-2 mb-1">
    <dt className="fw-normal">{label}</dt>
    <dd className="mb-0 text-end fw-bold text-nowrap" data-testid={testid}>
      {value}
    </dd>
  </div>
);

const ManageCows = ({
  farmer,
  game,
  readOnly = false,
  onBuyClick,
  onSellClick,
}) => {
  const isWideScreen = useMediaQuery(WIDE_SCREEN);
  // On a narrow screen, the note on prices is closed until the player opens
  // it: it is useful the first time, and in the way after that.
  const [isNoteOpen, setIsNoteOpen] = useState(false);
  const showNote = isWideScreen || isNoteOpen;

  return (
    <Card data-testid="ManageCows" className="h-100">
      <Card.Header as="h5" className="woodenboardtable">
        Manage Cows
      </Card.Header>
      <Card.Body
        style={
          // Stryker disable next-line all: don't test CSS params
          { backgroundColor: "rgb(245, 210, 140)" }
        }
      >
        <dl className="mb-2" data-testid="ManageCows-facts">
          <Fact
            label="🐮 Number of Cows"
            value={farmer.numOfCows}
            testid="ManageCows-numOfCows"
          />
          <Fact
            label="💵 Market Cow Price"
            value={`$${game?.cowPrice}`}
            testid="ManageCows-cowPrice"
          />
          <Fact
            label="Purchase Fee"
            value={`$${game?.purchaseFee ?? 0} per cow`}
            testid="ManageCows-purchaseFee"
          />
          <Fact
            label="Selling Fee"
            value={`$${game?.sellingFee ?? 0} per cow`}
            testid="ManageCows-sellingFee"
          />
          <Fact
            label="🥛 Current Milk Price"
            value={`$${game?.milkPrice}`}
            testid="ManageCows-milkPrice"
          />
        </dl>
        {readOnly ? (
          <p data-testid="ManageCows-ViewOnly">
            This page is for viewing only, cannot buy and sell cows.
          </p>
        ) : (
          <>
            {/* Side by side at every width, each filling its half */}
            <Row className="g-2 mb-3" data-testid="ManageCows-buttons">
              <Col>
                <Button
                  variant="outline-success"
                  className="w-100"
                  onClick={onBuyClick}
                  data-testid={"buy-cow-button"}
                >
                  Buy cows
                </Button>
              </Col>
              <Col>
                <Button
                  variant="outline-danger"
                  className="w-100"
                  onClick={onSellClick}
                  data-testid={"sell-cow-button"}
                >
                  Sell cows
                </Button>
              </Col>
            </Row>
            {isWideScreen ? (
              <p className="mb-1 fw-bold">How prices are worked out</p>
            ) : (
              <Button
                variant="link"
                className="p-0 mb-1 text-start"
                aria-expanded={isNoteOpen}
                aria-controls="ManageCows-note"
                onClick={() => setIsNoteOpen(!isNoteOpen)}
                data-testid="ManageCows-note-toggle"
              >
                {isNoteOpen ? "▾" : "▸"} How prices are worked out
              </Button>
            )}
            <ul
              id="ManageCows-note"
              hidden={!showNote}
              data-testid="ManageCows-note"
            >
              <li>
                Buying cows costs the current cow price plus the purchase fee
                per cow.
              </li>
              <li>
                Selling revenue is the current cow price multiplied by the
                health of the cow's herd (as a percentage), minus the selling
                fee per cow.
              </li>
            </ul>
          </>
        )}
      </Card.Body>
    </Card>
  );
};

export default ManageCows;

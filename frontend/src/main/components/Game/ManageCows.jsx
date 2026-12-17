import React from "react";
import { Card, Button, Row, Col } from "react-bootstrap";

const ManageCows = ({
  farmer,
  game,
  readOnly = false,
  onBuyClick,
  onSellClick,
}) => {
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
        {/* change $10 to info from fixture */}
        <Card.Title className="text-center">
          💵 Market Cow Price: ${game?.cowPrice}
        </Card.Title>
        <Card.Title className="text-center">
          Purchase Fee: ${game?.purchaseFee ?? 0} per cow
        </Card.Title>
        <Card.Title className="text-center">
          Selling Fee: ${game?.sellingFee ?? 0} per cow
        </Card.Title>
        <Card.Title className="text-center">
          🐮 Number of Cows: {farmer.numOfCows}
        </Card.Title>
        <Card.Title className="text-center">
          🥛 Current Milk Price: ${game?.milkPrice}
        </Card.Title>
        {readOnly ? (
          <>
            <p data-testid="ManageCows-ViewOnly">
              This page is for viewing only, cannot buy and sell cows.
            </p>
          </>
        ) : (
          <>
            <Row>
              <Col className="text-center">
                <Button
                  variant="outline-success"
                  onClick={onBuyClick}
                  data-testid={"buy-cow-button"}
                >
                  Buy cows
                </Button>
              </Col>
              <Col className="text-center">
                <Button
                  variant="outline-danger"
                  onClick={onSellClick}
                  data-testid={"sell-cow-button"}
                >
                  Sell cows
                </Button>
              </Col>
            </Row>
            <p>
              <b>Note:</b>
              <ul>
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
            </p>
          </>
        )}
      </Card.Body>
    </Card>
  );
};

export default ManageCows;

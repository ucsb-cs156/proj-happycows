import React from "react";
import { Card } from "react-bootstrap";
import { ProgressBar } from "react-bootstrap";

import CowFace from "main/components/Game/CowFace";

const FarmStats = ({ farmer }) => {
  return (
    <Card data-testid="FarmStats" className="h-100">
      <Card.Header as="h5" className="woodenboardtable">
        Your Farm Stats
      </Card.Header>
      <Card.Body
        style={
          // Stryker disable next-line all: don't test CSS params
          { backgroundColor: "rgb(245, 210, 140)" }
        }
      >
        {/* update total wealth and cow health with data from fixture */}
        <Card.Title className="text-center">
          💰 Total Wealth: ${farmer.totalWealth.toFixed(2)}
        </Card.Title>
        <Card.Text>Total Cows Bought: {farmer.cowsBought}</Card.Text>
        <Card.Text>Total Cows Sold: {farmer.cowsSold}</Card.Text>
        {/* The cow from the background, whose face shows the health. The
            cards often cover the one in the background (#457). */}
        <Card.Title
          className={
            // Stryker disable next-line all: don't test CSS params
            "d-flex align-items-center justify-content-center gap-2"
          }
        >
          <CowFace
            health={farmer.cowHealth}
            size={48}
            testid="FarmStats-cowFace"
          />
          <span>
            ❤️ Cow Health: {Math.round(farmer.cowHealth * 100) / 100}%
          </span>
        </Card.Title>
        <ProgressBar
          now={farmer.cowHealth}
          min={0}
          max={100}
          variant="danger"
        />
        <Card.Text>💀 Cow Deaths: {farmer.cowDeaths}</Card.Text>
      </Card.Body>
    </Card>
  );
};

export default FarmStats;

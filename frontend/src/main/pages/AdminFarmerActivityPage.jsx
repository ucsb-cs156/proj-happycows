import React from "react";
import { useParams } from "react-router";
import { Container } from "react-bootstrap";

import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import FarmerActivityTable from "main/components/Game/FarmerActivityTable";
import { useFarmer } from "main/utils/playPageData";
import { useBackend } from "main/utils/useBackend";

export default function AdminFarmerActivityPage() {
  const { gameId, userId } = useParams();

  const { data: farmer } = useFarmer({ gameId, userId });

  // Stryker disable all
  const { data: gamePlus } = useBackend([`/api/game/plus?id=${gameId}`], {
    method: "GET",
    url: "/api/game/plus",
    params: {
      id: gameId,
    },
  });
  // Stryker restore all

  return (
    <BasicLayout>
      <Container className="pt-2">
        <h1 data-testid="AdminFarmerActivityPage-title">
          Activity for <strong>{farmer?.username}</strong> in{" "}
          <strong>{gamePlus?.game?.name}</strong>
        </h1>
        <FarmerActivityTable
          gameId={gameId}
          userId={userId}
          testid="AdminFarmerActivityPage-table"
        />
      </Container>
    </BasicLayout>
  );
}

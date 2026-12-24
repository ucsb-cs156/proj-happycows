import React, { useEffect, useState } from "react";
import BasicLayout from "main/layouts/BasicLayout/BasicLayout";
import AdminGameCard from "main/components/Game/AdminGameCard";
import { useBackend } from "main/utils/useBackend";
import { useCurrentUser } from "main/utils/currentUser";
import { useAdminView, useInstructorView } from "main/utils/instructorView";
import {
  getFocusTargetId,
  scrollToFocusTarget,
} from "main/utils/focusScrollUtils";
import { Button, Row, Col, Container, Form } from "react-bootstrap";
import { useLocation, useNavigate } from "react-router";

export default function AdminListGamePageV2() {
  const { data: currentUser } = useCurrentUser();
  const location = useLocation();
  const navigate = useNavigate();
  // Only your own games in the instructor view, for an admin too (#500)
  const isAdmin = useAdminView();
  const instructorView = useInstructorView();
  const gamesUrl = instructorView
    ? "/api/game/managedplus"
    : "/api/game/allplus";
  const gamesParams = instructorView ? { ownOnly: true } : {};

  const [query, setQuery] = useState("");

  const handleQueryChange = (event) => {
    setQuery(event.target.value);
  };

  // Stryker disable  all
  const {
    data: game,
    error: _error,
    status: _status,
    isFetching,
  } = useBackend(
    [gamesUrl, gamesParams],
    { method: "GET", url: gamesUrl, params: gamesParams },
    [],
  );
  // Stryker restore  all

  const sortedGame = [...game].sort((a, b) => b.game.id - a.game.id);

  const filteredGame = sortedGame.filter((c) =>
    c.game.name.toLowerCase().includes(query.toLowerCase()),
  );

  const focusId = getFocusTargetId(location.search);

  useEffect(() => {
    // Wait until the (re)fetch settles so we scroll against the final layout,
    // then remove ?focus= from the URL so later data updates don't re-scroll.
    if (!focusId || isFetching || game.length === 0) {
      return;
    }
    scrollToFocusTarget({ targetId: focusId });
    navigate(location.pathname, { replace: true });
  }, [focusId, isFetching, game, navigate, location.pathname]);

  // Stryker disable all - styles that don't need to be mut tested
  const DownloadButtonStyle = {
    display: "flex",
    justifyContent: "flex-end",
  };
  // Stryker restore all

  return (
    <BasicLayout>
      <div className="pt-2">
        <Row className="pt-5 page-header align-items-center">
          <Col md={3}>
            <h2 style={{ margin: 0 }}>Games</h2>
          </Col>
          <Col md={6}>
            <div className="search-container">
              <Form.Control
                type="text"
                placeholder="Search by name..."
                value={query}
                onChange={handleQueryChange}
                data-testid="AdminListGamePage-Search"
                className="search-input"
              />
              <span className="search-icon-wrapper">🔍</span>
            </div>
          </Col>
          {isAdmin && (
            <Col md={3} style={DownloadButtonStyle}>
              <Button
                href="/api/gamestats/downloadAll"
                variant="outline-success"
                style={{ borderRadius: "30px", padding: "10px 20px" }}
              >
                Download All Stats
              </Button>
            </Col>
          )}
        </Row>
        <Container
          fluid
          className="pt-3"
          style={{ animation: "fadeInDown 1s ease-out" }}
        >
          {filteredGame &&
            filteredGame.map((common) => (
              <div key={common.game.id} id={String(common.game.id)}>
                <AdminGameCard commonItem={common} currentUser={currentUser} />
              </div>
            ))}
        </Container>
      </div>
    </BasicLayout>
  );
}

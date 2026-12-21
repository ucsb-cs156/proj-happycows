// The briefings of a game, as GET /api/game/consent-briefings returns them (see
// issue #506): never what anybody decided.
const test = {
  id: 8,
  title: "HappyCows trial",
  attachedAt: "2026-11-02T18:00:00Z",
  active: false,
  betaTestMode: true,
  protocolReference: null,
  detachable: false,
  decided: ["Ann Antelope"],
};

const approved = {
  id: 9,
  title: "HappyCows research study",
  attachedAt: "2026-12-02T18:00:00Z",
  active: true,
  betaTestMode: false,
  protocolReference: "Protocol 2026-123",
  detachable: false,
  decided: ["Bo Bison", "Cy Coyote", "Cy Coyote"],
};

const gameBriefingsFixtures = {
  asking: {
    gameName: "Chem Cows",
    briefings: [approved, test],
    notDecided: ["Ann Antelope"],
  },
  // nobody has answered the newest one
  detachable: {
    gameName: "Chem Cows",
    briefings: [{ ...approved, detachable: true, decided: [] }, test],
    notDecided: ["Ann Antelope", "Bo Bison"],
  },
  onlyOne: {
    gameName: "Chem Cows",
    briefings: [{ ...approved, detachable: true, decided: [] }],
    notDecided: [],
  },
  stopped: {
    gameName: "Chem Cows",
    briefings: [
      { ...approved, active: false, detachable: true, decided: [] },
      test,
    ],
    notDecided: [],
  },
  none: { gameName: "Chem Cows", briefings: [], notDecided: [] },
};

export { gameBriefingsFixtures };

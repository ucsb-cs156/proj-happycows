// A briefing, as GET /api/game/consent-briefing returns it, and the decisions
// that GET /api/consent-decisions/mine returns (see issues #443 and #444).
const content = {
  title: "HappyCows research study",
  element1: {
    text: "If you consent, we will study how students play HappyCows and how well the game works.",
    notApplicable: false,
  },
  element2: {
    text: "There are no known risks or discomforts associated with playing this game.",
    notApplicable: false,
  },
  element3: {
    text: "Your participation may help improve the game for future students.",
    notApplicable: false,
  },
  element4: { text: "", notApplicable: true },
  element5: {
    text: "We will make every effort to keep your data confidential.",
    notApplicable: false,
  },
  element6: { text: "", notApplicable: true },
  element7: {
    text: "Contact your instructor with questions about this research.",
    notApplicable: false,
  },
  element8: {
    text: "Your decision will not affect your course grade.",
    notApplicable: false,
  },
  element9: {
    text: "De-identified data may be shared with other researchers.",
    notApplicable: false,
  },
};

const betaBriefing = {
  id: 8,
  ownerId: 2,
  createdAt: "2026-11-01T10:00:00Z",
  content,
  betaTestMode: true,
  locked: true,
  protocolReference: null,
  clonedFromId: null,
};

const approvedBriefing = {
  ...betaBriefing,
  id: 9,
  content: { ...content, title: "HappyCows research study, approved" },
  betaTestMode: false,
  protocolReference: "Protocol 2026-123",
};

export const consentFixtures = {
  betaBriefing,
  approvedBriefing,
  // The game is "Chem Cows", with id 12.
  game: { id: 12, name: "Chem Cows", consentBriefingId: 8 },
  // Newest first: a no to briefing 8, after a yes to it
  decisions: [
    {
      id: 21,
      gameId: 12,
      gameName: "Chem Cows",
      consentBriefing: betaBriefing,
      agreed: false,
      fullName: "Pat Player",
      decidedAt: "2026-12-05T18:00:00Z",
    },
    {
      id: 20,
      gameId: 12,
      gameName: "Chem Cows",
      consentBriefing: betaBriefing,
      agreed: true,
      fullName: "Pat Player",
      decidedAt: "2026-12-01T18:00:00Z",
    },
  ],
};

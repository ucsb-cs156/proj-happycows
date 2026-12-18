import ConsentBriefingView from "main/components/ConsentBriefings/ConsentBriefingView";

export default {
  title: "components/ConsentBriefings/ConsentBriefingView",
  component: ConsentBriefingView,
};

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

export const BetaTest = {
  args: {
    briefing: {
      id: 1,
      content,
      betaTestMode: true,
      locked: true,
      protocolReference: null,
    },
  },
};

export const Approved = {
  args: {
    briefing: {
      id: 2,
      content,
      betaTestMode: false,
      locked: true,
      protocolReference: "HSC-1234",
    },
  },
};

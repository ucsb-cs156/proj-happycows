import BriefingApproval from "main/components/ConsentBriefings/BriefingApproval";

export default {
  title: "components/ConsentBriefings/BriefingApproval",
  component: BriefingApproval,
};

const draft = {
  id: 7,
  betaTestMode: true,
  protocolReference: null,
  locked: false,
  content: { title: "HappyCows research study", complete: true },
};
const approved = {
  ...draft,
  betaTestMode: false,
  protocolReference: "HSC-1234",
};

export const Draft = { args: { briefing: draft, isAdmin: true } };
export const DraftForAnInstructor = {
  args: { briefing: draft, isAdmin: false },
};
export const TestInAGame = {
  args: { briefing: { ...draft, locked: true }, isAdmin: true },
};
export const NotComplete = {
  args: { briefing: { ...draft, content: null }, isAdmin: true },
};
export const Approved = { args: { briefing: approved, isAdmin: true } };

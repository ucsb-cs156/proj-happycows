import { action } from "storybook/actions";
import ConsentBriefingForm from "main/components/ConsentBriefings/ConsentBriefingForm";

export default {
  title: "components/ConsentBriefings/ConsentBriefingForm",
  component: ConsentBriefingForm,
};

const Template = (args) => <ConsentBriefingForm {...args} />;

export const CreateDraft = Template.bind({});
CreateDraft.args = {
  submitText: "Save draft",
  onSubmit: action("onSubmit"),
  onChange: action("onChange"),
};

export const ExistingBriefing = Template.bind({});
ExistingBriefing.args = {
  initialContents: {
    title: "HappyCows research study",
    element1: {
      text: "This study looks at how the HappyCows game supports learning.",
      notApplicable: false,
    },
    element2: { text: "", notApplicable: false },
    element3: { text: "", notApplicable: false },
    element4: { text: "", notApplicable: true },
    element5: { text: "", notApplicable: false },
    element6: { text: "", notApplicable: true },
    element7: { text: "", notApplicable: false },
    element8: { text: "", notApplicable: false },
    element9: { text: "", notApplicable: false },
  },
  submitText: "Update briefing",
  onSubmit: action("onSubmit"),
  onChange: action("onChange"),
};

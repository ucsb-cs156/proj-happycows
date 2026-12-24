import {
  fireEvent,
  render,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import { useState } from "react";
import { vi } from "vitest";
import ConsentBriefingForm from "main/components/ConsentBriefings/ConsentBriefingForm";
import ConsentBriefingView from "main/components/ConsentBriefings/ConsentBriefingView";

const makeContents = () => ({
  title: "HappyCows research study",
  ...Object.fromEntries(
    Array.from({ length: 9 }, (_, index) => [
      `element${index + 1}`,
      { text: `Briefing details ${index + 1}`, notApplicable: false },
    ]),
  ),
});

const initialPreviewContents = makeContents();

const expectedSectionGuidance = [
  {
    label:
      "Research purpose, expected duration, procedures, and experimental procedures",
    guidance:
      "Explain that this involves research, its purpose and duration, what participants will do, and any experimental procedures.",
    example:
      "The HappyCows game is designed to help you learn some of the material in this course in a fun way. Your instructor is collaborating with [insert names here] to collect and publish data about whether the game is working as intended. If you give your consent, we will use data from how you play the game, along with your responses to some of the homework and exams in the course to study how students play the game, and how well the game works. We will anonymize your data before reporting anything in published articles.",
  },
  {
    label: "Reasonably foreseeable risks or discomforts",
    guidance:
      "Describe any risks or discomforts participants may reasonably experience.",
    example:
      "There are no known risks or discomfort associated with playing this game, or giving your consent to participate in the research.",
  },
  {
    label: "Expected benefits",
    guidance:
      "Describe benefits to participants or others; say when there are no direct benefits.",
    example:
      "There are no direct benefits to you for allowing us to use your data for research. However, your participation may help us to improve the game for future students, both at UCSB and beyond.",
  },
  {
    label: "Alternative procedures or courses of treatment",
    guidance:
      "Describe advantageous alternatives, if applicable. The design document notes this is likely irrelevant to HappyCows and can be omitted. No example was provided.",
  },
  {
    label: "Confidentiality of records",
    guidance:
      "Explain how identifying records will be protected, who can access them, and any limits to confidentiality.",
    example:
      "Note that we will make every effort to keep the data from this game confidential to the extent allowable; it will be shared only with course staff, with the small team that maintains the HappyCows software (Prof. Phill Conrad of the Computer Science department). We should note that while it is our intent to keep your records confidential, we cannot ensure absolute confidentiality since educational and research data is subject to subpoena (though we consider this to be an unlikely outcome.)",
  },
  {
    label:
      "Treatment, compensation, and further information for research-related injury",
    guidance:
      "For research involving more than minimal risk, explain available treatment, compensation, and where to get information. The design document notes this is likely not relevant to HappyCows and can be omitted. No example was provided.",
  },
  {
    label: "Research and participant-rights contacts",
    guidance:
      "Provide contacts for questions about the research, participant rights, and research-related injury.",
    example:
      "If you have any questions about your rights pertaining to this research, you are encouraged to ask your instructor. Or you may also contact the Office of Human Subjects via their website: https://www.research.ucsb.edu/human-subjects/about, via email at hsc@research.ucsb.edu, via telephone at 805-893-3807 or 805-893-4290, via fax at 805-893-2611, or via mail at: Human Subjects Coordinator, Office of Research, 3227 Cheadle Hall, University of California, Santa Barbara, Santa Barbara, CA 93106-2050.",
  },
  {
    label: "Voluntary participation and the right to withdraw",
    guidance:
      "Explain that participation is voluntary, refusal has no penalty, and participants may withdraw without penalty.",
    example:
      "While participation in the game may be required as a course activity, your informed consent decision (i.e. whether you say yes or no below) will not be made available to the instructor or course staff before course grades are assigned, and therefore cannot and will not impact your grade in this course. Your instructor can see whether you have answered this question, so that they can remind you to answer, but not what you answered. In addition, if you change your mind about participation, you may update your consent decision at any time by logging into the HappyCows website, and then clicking on your email address in the upper right hand corner (on a phone or a small screen, it is in the menu, ☰). There you will find a place where you can see your previous informed consent decisions and update them.",
  },
  {
    label: "Use or sharing of information in future research",
    guidance:
      "Explain whether identifiable information may be de-identified and used or shared for future research.",
    example:
      "Note that for consenting students, data that has had personally identifying information removed (i.e. anonymized data) may be made available to other researchers for analysis. This kind of 'open data sharing' is common in current research, and make research more reliable and repeatable.",
  },
];

function LivePreviewHarness() {
  const [previewContent, setPreviewContent] = useState(initialPreviewContents);
  return (
    <>
      <ConsentBriefingForm
        initialContents={initialPreviewContents}
        onChange={setPreviewContent}
      />
      <ConsentBriefingView
        briefing={{
          id: 19,
          content: previewContent,
          betaTestMode: true,
        }}
      />
    </>
  );
}

describe("ConsentBriefingForm", () => {
  it("renders all nine element labels, guidance, and exact example language", () => {
    render(<ConsentBriefingForm />);

    expect(
      screen.getByTestId("ConsentBriefingForm-hsc-warning"),
    ).toHaveTextContent(
      "Sample language and examples are illustrative only and have NOT been reviewed or approved by the Human Subjects Committee (HSC). Customize this briefing and obtain HSC approval or an exemption determination before using it for research.",
    );

    expectedSectionGuidance.forEach(({ label, guidance }, index) => {
      const key = `element${index + 1}`;
      const fieldLabel = `46.116(b)(${index + 1}): ${label}`;
      const textarea = screen.getByLabelText(fieldLabel);
      const group = textarea.closest(".mb-3");

      expect(textarea).toHaveAttribute(
        "data-testid",
        `ConsentBriefingForm-${key}-text`,
      );
      expect(group).toHaveTextContent(guidance);
      const notApplicable = within(group).getByRole("checkbox", {
        name: "Not applicable",
      });
      expect(notApplicable).toHaveAttribute(
        "id",
        `consentBriefing-${key}-notApplicable`,
      );
    });

    expectedSectionGuidance
      .filter(({ example }) => Boolean(example))
      .forEach((section) => {
        const { example } = section;
        const key = `element${expectedSectionGuidance.indexOf(section) + 1}`;
        const textarea = screen.getByTestId(`ConsentBriefingForm-${key}-text`);
        const group = textarea.closest(".mb-3");
        expect(group).toHaveTextContent(`Example: ${example}`);
        const exampleButton = within(group).getByRole("button", {
          name: "Use example",
        });
        expect(exampleButton).toHaveAttribute(
          "data-testid",
          `ConsentBriefingForm-${key}-useExample`,
        );
        fireEvent.click(exampleButton);
        expect(textarea).toHaveValue(example);
      });

    expectedSectionGuidance
      .filter(({ example }) => !example)
      .forEach(({ label }) => {
        const index = expectedSectionGuidance.findIndex(
          (section) => section.label === label,
        );
        const group = screen
          .getByTestId(`ConsentBriefingForm-element${index + 1}-text`)
          .closest(".mb-3");
        expect(group).toHaveTextContent("No example was provided.");
        expect(
          within(group).queryByRole("button", { name: "Use example" }),
        ).not.toBeInTheDocument();
      });
  });

  it("submits a draft with incomplete elements", async () => {
    const onSubmit = vi.fn();
    render(<ConsentBriefingForm onSubmit={onSubmit} />);

    expect(screen.getByTestId("ConsentBriefingForm-title")).toHaveValue("");
    expect(screen.getByTestId("ConsentBriefingForm-submit")).toHaveTextContent(
      "Save",
    );
    fireEvent.change(screen.getByTestId("ConsentBriefingForm-title"), {
      target: { value: "Working draft" },
    });
    fireEvent.change(screen.getByTestId("ConsentBriefingForm-element1-text"), {
      target: { value: "Research purpose and procedures" },
    });
    fireEvent.click(screen.getByTestId("ConsentBriefingForm-submit"));

    await waitFor(() => expect(onSubmit).toHaveBeenCalledTimes(1));
    expect(onSubmit).toHaveBeenCalledWith({
      title: "Working draft",
      element1: {
        text: "Research purpose and procedures",
        notApplicable: false,
      },
      element2: { text: "", notApplicable: false },
      element3: { text: "", notApplicable: false },
      element4: { text: "", notApplicable: false },
      element5: { text: "", notApplicable: false },
      element6: { text: "", notApplicable: false },
      element7: { text: "", notApplicable: false },
      element8: { text: "", notApplicable: false },
      element9: { text: "", notApplicable: false },
    });
  });

  it("emits the current content on initial render and while editing", async () => {
    const onChange = vi.fn();
    render(<ConsentBriefingForm onChange={onChange} />);

    await waitFor(() =>
      expect(onChange).toHaveBeenCalledWith({
        title: "",
        element1: { text: "", notApplicable: false },
        element2: { text: "", notApplicable: false },
        element3: { text: "", notApplicable: false },
        element4: { text: "", notApplicable: false },
        element5: { text: "", notApplicable: false },
        element6: { text: "", notApplicable: false },
        element7: { text: "", notApplicable: false },
        element8: { text: "", notApplicable: false },
        element9: { text: "", notApplicable: false },
      }),
    );
    fireEvent.change(screen.getByTestId("ConsentBriefingForm-title"), {
      target: { value: "Live preview draft" },
    });
    await waitFor(() =>
      expect(onChange.mock.calls.at(-1)[0].title).toBe("Live preview draft"),
    );

    fireEvent.change(screen.getByTestId("ConsentBriefingForm-element1-text"), {
      target: { value: "Updated preview content" },
    });
    await waitFor(() =>
      expect(onChange.mock.calls.at(-1)[0].element1.text).toBe(
        "Updated preview content",
      ),
    );
  });

  it("resets values when updated initial content arrives", async () => {
    const firstContents = { ...makeContents(), title: "First briefing" };
    const updatedContents = { ...makeContents(), title: "Updated briefing" };
    const { rerender } = render(
      <ConsentBriefingForm initialContents={firstContents} />,
    );

    fireEvent.change(screen.getByTestId("ConsentBriefingForm-title"), {
      target: { value: "Unsaved local edit" },
    });
    rerender(<ConsentBriefingForm initialContents={updatedContents} />);

    await waitFor(() =>
      expect(screen.getByTestId("ConsentBriefingForm-title")).toHaveValue(
        "Updated briefing",
      ),
    );
    expect(screen.getByTestId("ConsentBriefingForm-element9-text")).toHaveValue(
      updatedContents.element9.text,
    );
  });

  it("preserves user edits when initial contents later becomes null", () => {
    const { rerender } = render(
      <ConsentBriefingForm initialContents={{ title: "Initial briefing" }} />,
    );

    fireEvent.change(screen.getByTestId("ConsentBriefingForm-title"), {
      target: { value: "User edit" },
    });
    rerender(<ConsentBriefingForm initialContents={null} />);

    expect(screen.getByTestId("ConsentBriefingForm-title")).toHaveValue(
      "User edit",
    );
  });

  it("normalizes partial initial content for the remaining elements", async () => {
    const onSubmit = vi.fn();
    render(
      <ConsentBriefingForm
        initialContents={{ title: "Partial briefing" }}
        onSubmit={onSubmit}
      />,
    );

    expect(screen.getByTestId("ConsentBriefingForm-title")).toHaveValue(
      "Partial briefing",
    );
    expect(screen.getByTestId("ConsentBriefingForm-element9-text")).toHaveValue(
      "",
    );
    expect(
      screen.getByTestId("ConsentBriefingForm-element9-notApplicable"),
    ).not.toBeChecked();
    fireEvent.click(screen.getByTestId("ConsentBriefingForm-submit"));

    await waitFor(() =>
      expect(onSubmit).toHaveBeenCalledWith(
        expect.objectContaining({
          element9: { text: "", notApplicable: false },
        }),
      ),
    );
  });

  it("uses the latest live-preview callback after it changes", async () => {
    const firstOnChange = vi.fn();
    const latestOnChange = vi.fn();
    const { rerender } = render(
      <ConsentBriefingForm onChange={firstOnChange} />,
    );
    await waitFor(() => expect(firstOnChange).toHaveBeenCalled());

    rerender(<ConsentBriefingForm onChange={latestOnChange} />);
    fireEvent.change(screen.getByTestId("ConsentBriefingForm-title"), {
      target: { value: "Latest callback" },
    });

    await waitFor(() =>
      expect(latestOnChange).toHaveBeenCalledWith(
        expect.objectContaining({ title: "Latest callback" }),
      ),
    );
  });

  it("updates the player preview as unsaved form content changes", async () => {
    render(<LivePreviewHarness />);

    fireEvent.change(screen.getByTestId("ConsentBriefingForm-element1-text"), {
      target: { value: "Live player preview text" },
    });

    expect(
      await screen.findByText("Live player preview text"),
    ).toBeInTheDocument();
    expect(
      screen.getByTestId("ConsentBriefingView-beta-notice"),
    ).toBeInTheDocument();
  });

  it("loads existing content and submits not-applicable values", async () => {
    const onSubmit = vi.fn();
    const initialContents = makeContents();
    initialContents.element4 = { text: "", notApplicable: true };
    render(
      <ConsentBriefingForm
        initialContents={initialContents}
        onSubmit={onSubmit}
        submitText="Update briefing"
      />,
    );

    expect(screen.getByTestId("ConsentBriefingForm-title")).toHaveValue(
      initialContents.title,
    );
    expect(screen.getByTestId("ConsentBriefingForm-element2-text")).toHaveValue(
      initialContents.element2.text,
    );
    expect(
      screen.getByTestId("ConsentBriefingForm-element4-notApplicable"),
    ).toBeChecked();
    expect(screen.getByTestId("ConsentBriefingForm-submit")).toHaveTextContent(
      "Update briefing",
    );

    fireEvent.click(screen.getByTestId("ConsentBriefingForm-submit"));
    await waitFor(() => expect(onSubmit).toHaveBeenCalledTimes(1));
    expect(onSubmit.mock.calls[0][0].element4).toEqual({
      text: "",
      notApplicable: true,
    });
  });

  it("requires a title but leaves all briefing elements optional for drafts", async () => {
    const onSubmit = vi.fn();
    render(<ConsentBriefingForm onSubmit={onSubmit} />);

    fireEvent.click(screen.getByTestId("ConsentBriefingForm-submit"));
    expect(
      await screen.findByText("A briefing title is required."),
    ).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();

    fireEvent.change(screen.getByTestId("ConsentBriefingForm-title"), {
      target: { value: "Draft" },
    });
    fireEvent.click(screen.getByTestId("ConsentBriefingForm-submit"));
    await waitFor(() => expect(onSubmit).toHaveBeenCalledTimes(1));
  });

  it("allows valid submission when no submit callback is supplied", () => {
    render(<ConsentBriefingForm />);

    fireEvent.change(screen.getByTestId("ConsentBriefingForm-title"), {
      target: { value: "No-op submit" },
    });
    fireEvent.click(screen.getByTestId("ConsentBriefingForm-submit"));

    expect(
      screen.getByTestId("ConsentBriefingForm-submit"),
    ).toBeInTheDocument();
  });

  it("disables fields and submit button when disabled", () => {
    render(<ConsentBriefingForm disabled />);

    expect(screen.getByTestId("ConsentBriefingForm-title")).toBeDisabled();
    expect(
      screen.getByTestId("ConsentBriefingForm-element1-text"),
    ).toBeDisabled();
    expect(
      screen.getByTestId("ConsentBriefingForm-element1-notApplicable"),
    ).toBeDisabled();
    expect(screen.getByTestId("ConsentBriefingForm-submit")).toBeDisabled();
  });
});

describe("ConsentBriefingView", () => {
  it("renders the saved briefing without authoring or decision controls", () => {
    const contents = makeContents();
    contents.element1.text = "Briefing details 1\ncontinued on another line";
    const briefing = {
      id: 17,
      content: contents,
      locked: true,
      betaTestMode: false,
      protocolReference: "HSC-1234",
    };
    render(<ConsentBriefingView briefing={briefing} />);
    const contentParagraphs = screen.getAllByText(/Briefing details/);

    expect(
      screen.getByRole("heading", { name: briefing.content.title }),
    ).toBeInTheDocument();
    expect(
      screen.getByTestId("ConsentBriefingView-protocol-reference"),
    ).toHaveTextContent("Approved protocol or exemption reference: HSC-1234");
    expectedSectionGuidance.forEach(({ label }, index) => {
      const key = `element${index + 1}`;
      expect(
        screen.getByRole("heading", {
          level: 3,
          name: `46.116(b)(${index + 1}): ${label}`,
        }),
      ).toBeInTheDocument();
      const contentText = contentParagraphs[index];
      expect(contentText).toBeInTheDocument();
      expect(contentText.textContent).toBe(briefing.content[key].text);
      expect(contentText.style.whiteSpace).toBe("pre-wrap");
    });
    expect(
      screen.queryByTestId("ConsentBriefingView-beta-notice"),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByText(/electronic signature|I agree|I do not agree/i),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId("ConsentBriefingView-hsc-warning"),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId("ConsentBriefingForm-hsc-warning"),
    ).not.toBeInTheDocument();
  });

  it("shows beta status from the saved entity and renders not-applicable elements", () => {
    const content = makeContents();
    content.element4 = { text: "Ignored text", notApplicable: true };
    render(
      <ConsentBriefingView
        briefing={{
          id: 18,
          content,
          betaTestMode: true,
          protocolReference: "Must not show in beta mode",
        }}
      />,
    );

    expect(
      screen.getByTestId("ConsentBriefingView-beta-notice"),
    ).toHaveTextContent(
      "Beta test mode: this briefing is for testing the software only. It is not legally binding and will not be used as a basis for actual research.",
    );
    const betaNotice = screen.getByTestId("ConsentBriefingView-beta-notice");
    const title = screen.getByRole("heading", { name: content.title });
    expect(
      betaNotice.compareDocumentPosition(title) &
        Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy();
    expect(screen.getByText("Not applicable.")).toBeInTheDocument();
    expect(
      screen.queryByTestId("ConsentBriefingView-protocol-reference"),
    ).not.toBeInTheDocument();
  });

  it("handles absent briefing content and unavailable briefing", () => {
    const { rerender } = render(<ConsentBriefingView briefing={null} />);
    expect(
      screen.getByText("Consent briefing unavailable."),
    ).toBeInTheDocument();

    rerender(
      <ConsentBriefingView briefing={{ betaTestMode: false, content: null }} />,
    );
    expect(screen.getAllByText("No information provided.")).toHaveLength(9);
  });
});

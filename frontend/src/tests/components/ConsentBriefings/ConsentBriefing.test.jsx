import { fireEvent, render, screen, waitFor } from "@testing-library/react";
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
  it("warns authors that sample language is not HSC approved", () => {
    render(<ConsentBriefingForm />);

    expect(
      screen.getByTestId("ConsentBriefingForm-hsc-warning"),
    ).toHaveTextContent("NOT been reviewed or approved");
    expect(
      screen.getByTestId("ConsentBriefingForm-element1-useExample"),
    ).toHaveTextContent("Use example");
    expect(
      screen.queryByTestId("ConsentBriefingForm-element4-useExample"),
    ).not.toBeInTheDocument();
    expect(
      screen.queryByTestId("ConsentBriefingForm-element6-useExample"),
    ).not.toBeInTheDocument();
    expect(screen.getAllByText(/No example was provided/)).toHaveLength(2);
  });

  it("uses the full supplied example as a starting point", () => {
    render(<ConsentBriefingForm />);

    fireEvent.click(
      screen.getByTestId("ConsentBriefingForm-element8-useExample"),
    );

    expect(
      screen.getByTestId("ConsentBriefingForm-element8-text").value,
    ).toContain("if you change your mind about participation");
  });

  it("submits a draft with incomplete elements", async () => {
    const onSubmit = vi.fn();
    render(<ConsentBriefingForm onSubmit={onSubmit} />);

    fireEvent.change(screen.getByTestId("ConsentBriefingForm-title"), {
      target: { value: "Working draft" },
    });
    fireEvent.change(screen.getByTestId("ConsentBriefingForm-element1-text"), {
      target: { value: "Research purpose and procedures" },
    });
    fireEvent.click(screen.getByTestId("ConsentBriefingForm-submit"));

    await waitFor(() => expect(onSubmit).toHaveBeenCalledTimes(1));
    const submittedContent = onSubmit.mock.calls[0][0];
    expect(submittedContent.title).toBe("Working draft");
    expect(submittedContent.element1).toEqual({
      text: "Research purpose and procedures",
      notApplicable: false,
    });
    expect(submittedContent.element2).toEqual({
      text: "",
      notApplicable: false,
    });
    expect(Object.keys(submittedContent)).toHaveLength(10);
  });

  it("emits the current content on initial render and while editing", async () => {
    const onChange = vi.fn();
    render(<ConsentBriefingForm onChange={onChange} />);

    await waitFor(() => expect(onChange).toHaveBeenCalled());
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
    const briefing = {
      id: 17,
      content: makeContents(),
      locked: true,
      betaTestMode: false,
      protocolReference: "HSC-1234",
    };
    render(<ConsentBriefingView briefing={briefing} />);

    expect(
      screen.getByRole("heading", { name: briefing.content.title }),
    ).toBeInTheDocument();
    expect(
      screen.getByText(briefing.content.element1.text),
    ).toBeInTheDocument();
    expect(
      screen.getByTestId("ConsentBriefingView-protocol-reference"),
    ).toHaveTextContent("HSC-1234");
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
    expect(screen.getAllByRole("heading", { level: 3 })).toHaveLength(9);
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
          protocolReference: null,
        }}
      />,
    );

    expect(
      screen.getByTestId("ConsentBriefingView-beta-notice"),
    ).toHaveTextContent("not legally binding");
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

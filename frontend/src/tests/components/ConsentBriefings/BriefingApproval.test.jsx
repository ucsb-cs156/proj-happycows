import {
  fireEvent,
  render,
  screen,
  waitFor,
  within,
} from "@testing-library/react";
import { QueryClient, QueryClientProvider, useQuery } from "react-query";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import BriefingApproval from "main/components/ConsentBriefings/BriefingApproval";
import { vi } from "vitest";

const mockToast = vi.hoisted(() => Object.assign(vi.fn(), { error: vi.fn() }));
vi.mock("react-toastify", () => ({ toast: mockToast }));

describe("BriefingApproval", () => {
  const axiosMock = new AxiosMockAdapter(axios);
  const URL = "/api/consent-briefings/7/approve";
  const draft = {
    id: 7,
    betaTestMode: true,
    protocolReference: null,
    locked: false,
    content: { title: "Study", complete: true },
  };
  const approved = {
    ...draft,
    betaTestMode: false,
    protocolReference: "HSC-42",
  };

  beforeEach(() => {
    axiosMock.reset();
    axiosMock.onPost(URL).reply(200, approved);
    axiosMock.onDelete(URL).reply(200, draft);
    mockToast.error.mockClear();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  // Stands for the page, which loads the briefing
  const load = vi.fn();
  const loadOther = vi.fn();
  const Page = ({ briefing, isAdmin }) => {
    useQuery(["/api/consent-briefings/7"], load);
    useQuery(["/api/consent-briefings/8"], loadOther);
    return <BriefingApproval briefing={briefing} isAdmin={isAdmin} />;
  };

  const show = (briefing, isAdmin = true) => {
    for (const query of [load, loadOther]) {
      query.mockReset();
      query.mockResolvedValue({});
    }
    return render(
      <QueryClientProvider client={new QueryClient()}>
        <Page briefing={briefing} isAdmin={isAdmin} />
      </QueryClientProvider>,
    );
  };

  const panel = () => screen.getByTestId("BriefingApproval");
  const buttons = () =>
    screen.queryAllByRole("button").map((button) => button.textContent);
  const openWindow = (name) => {
    fireEvent.click(screen.getByRole("button", { name }));
    return screen.getByTestId("BriefingApproval-modal");
  };
  const reference = () =>
    screen.getByLabelText("Protocol number or exemption reference");
  const enter = (value) => fireEvent.change(reference(), { target: { value } });

  test("an admin approves a briefing with its reference", async () => {
    show(draft);
    expect(panel()).toHaveClass("alert-warning", "d-print-none");
    expect(panel()).toHaveTextContent(
      /^Beta testing\. Players are told that this is only a test, and their data can't be used for research\.Approve$/,
    );
    const modal = openWindow("Approve");
    expect(modal).toHaveTextContent(
      /^Approve this briefingDo this only after the Human Subjects Committee has approved exactly this text, or decided that it is exempt\. Players will no longer be told that it is only a test, and the data of those who say yes can be used for research\./,
    );
    expect(reference()).toHaveValue("");
    await waitFor(() => expect(load).toHaveBeenCalledTimes(1));

    enter("HSC-42");
    fireEvent.click(within(modal).getByRole("button", { name: "Approve" }));

    await waitFor(() => expect(modal).not.toBeInTheDocument());
    expect(JSON.parse(axiosMock.history.post[0].data)).toEqual({
      protocolReference: "HSC-42",
    });
    // the page loads the briefing again, and nothing else
    await waitFor(() => expect(load).toHaveBeenCalledTimes(2));
    expect(loadOther).toHaveBeenCalledTimes(1);
  });

  test("the reference is required, and has to fit", async () => {
    show(draft);
    const modal = openWindow("Approve");
    const approve = within(modal).getByRole("button", { name: "Approve" });

    fireEvent.click(approve);
    expect(
      await screen.findByText(
        "Enter the protocol number or exemption reference.",
      ),
    ).toBeInTheDocument();
    expect(reference()).toHaveClass("is-invalid");
    enter("HSC-42");
    await waitFor(() => expect(reference()).not.toHaveClass("is-invalid"));
    enter("   ");
    expect(
      await screen.findByText(
        "Enter the protocol number or exemption reference.",
      ),
    ).toBeInTheDocument();
    enter("x".repeat(256));
    expect(
      await screen.findByText("The reference can have at most 255 characters."),
    ).toBeInTheDocument();
    enter("x".repeat(255));
    await waitFor(() => expect(reference()).not.toHaveClass("is-invalid"));
    expect(axiosMock.history.post).toHaveLength(0);
  });

  test("shows why the server refuses, and leaves the window open", async () => {
    axiosMock.onPost(URL).reply(400, { message: "It is not complete." });
    show(draft);
    const modal = openWindow("Approve");
    enter("HSC-42");
    const approve = within(modal).getByRole("button", { name: "Approve" });
    fireEvent.click(approve);

    await waitFor(() =>
      expect(mockToast.error).toHaveBeenCalledWith("It is not complete."),
    );
    expect(modal).toBeInTheDocument();
    await waitFor(() => expect(approve).toBeEnabled());
  });

  test("a request is sent only once", async () => {
    axiosMock.onPost(URL).reply(() => new Promise(() => {}));
    axiosMock.onDelete(URL).reply(() => new Promise(() => {}));
    vi.spyOn(window, "confirm").mockReturnValue(true);
    show(approved);
    const withdraw = screen.getByRole("button", {
      name: "Take the approval away",
    });
    const modal = openWindow("Correct the reference");
    const save = within(modal).getByRole("button", { name: "Save" });
    expect(save).toBeEnabled();
    expect(withdraw).toBeEnabled();

    fireEvent.click(save);
    fireEvent.click(withdraw);

    await waitFor(() => expect(save).toBeDisabled());
    await waitFor(() => expect(withdraw).toBeDisabled());
  });

  test("an admin corrects the reference, also in a game", async () => {
    show({ ...approved, locked: true });
    expect(panel()).toHaveClass("alert-success");
    expect(panel().querySelectorAll("p")).toHaveLength(1);
    expect(panel()).toHaveTextContent(
      /^Approved \(HSC-42\)\. Players see the reference above the title\. If anybody changes the text, the briefing needs a new approval\.Correct the reference$/,
    );

    const modal = openWindow("Correct the reference");
    expect(modal).toHaveTextContent(
      /^Correct the referenceProtocol number or exemption reference/,
    );
    expect(reference()).toHaveValue("HSC-42");
    enter("HSC-43");
    fireEvent.click(within(modal).getByRole("button", { name: "Save" }));

    await waitFor(() => expect(axiosMock.history.post).toHaveLength(1));
    expect(JSON.parse(axiosMock.history.post[0].data)).toEqual({
      protocolReference: "HSC-43",
    });
  });

  test("the window can be closed without saving, and forgets what was typed", async () => {
    show(approved);
    const modal = openWindow("Correct the reference");
    enter("typo");
    fireEvent.click(within(modal).getByRole("button", { name: "Cancel" }));
    await waitFor(() => expect(modal).not.toBeInTheDocument());

    const again = openWindow("Correct the reference");
    expect(reference()).toHaveValue("HSC-42");
    fireEvent.click(within(again).getByRole("button", { name: "Close" }));
    await waitFor(() => expect(again).not.toBeInTheDocument());
    expect(axiosMock.history.post).toHaveLength(0);
  });

  test("an admin takes the approval away, after confirming it", async () => {
    const confirm = vi.spyOn(window, "confirm").mockReturnValue(false);
    show(approved);
    await waitFor(() => expect(load).toHaveBeenCalledTimes(1));
    const withdraw = screen.getByRole("button", {
      name: "Take the approval away",
    });
    fireEvent.click(withdraw);
    expect(confirm).toHaveBeenCalledWith(
      "Players will be told that this is only a test, until somebody approves the briefing again. Continue?",
    );
    expect(axiosMock.history.delete).toHaveLength(0);

    confirm.mockReturnValue(true);
    fireEvent.click(withdraw);
    await waitFor(() => expect(axiosMock.history.delete).toHaveLength(1));
    await waitFor(() => expect(load).toHaveBeenCalledTimes(2));
  });

  test.each([
    [
      "in a game",
      { locked: true },
      /^Beta testing\..* take it off the game first: List Games has a Consent Briefings button for each game\./,
    ],
    [
      "not complete",
      { content: { title: "Study", complete: false } },
      /^Beta testing\..*This briefing isn't complete yet, so it can't be approved\. It needs a title, and each section needs a text, or has to be marked as not applicable\.$/,
    ],
    ["without content", { content: null }, /This briefing isn't complete yet/],
  ])(
    "says why a briefing that is %s can't be approved",
    (_name, change, text) => {
      const { unmount } = show({ ...draft, ...change });
      expect(panel()).toHaveTextContent(text);
      expect(buttons()).toEqual([]);
      unmount();

      show({ ...draft, ...change }, false);
      expect(panel()).toHaveTextContent(text);
      expect(panel()).not.toHaveTextContent("Human Subjects Committee");
    },
  );

  test("an instructor sees what to do, but no buttons", () => {
    const { unmount } = show(draft, false);
    expect(panel()).toHaveTextContent(
      /research\.Download it, and submit it to the Human Subjects Committee\. Once the committee has approved it, an admin can approve it here\.$/,
    );
    expect(buttons()).toEqual([]);
    unmount();

    show(approved, false);
    expect(panel()).toHaveTextContent(/needs a new approval\.$/);
    expect(buttons()).toEqual([]);
  });
});

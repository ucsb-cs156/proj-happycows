import {
  act,
  fireEvent,
  render,
  screen,
  waitFor,
} from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter, Route, Routes } from "react-router";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import AdminConsentBriefingsPage from "main/pages/AdminConsentBriefingsPage";
import AdminCreateConsentBriefingPage from "main/pages/AdminCreateConsentBriefingPage";
import AdminEditConsentBriefingPage from "main/pages/AdminEditConsentBriefingPage";
import AdminViewConsentBriefingPage from "main/pages/AdminViewConsentBriefingPage";
import { vi } from "vitest";
import * as backend from "main/utils/useBackend";

const mockedNavigate = vi.fn();
const mockToast = vi.hoisted(() => Object.assign(vi.fn(), { error: vi.fn() }));

vi.mock("react-toastify", async () => ({
  ...(await vi.importActual("react-toastify")),
  toast: mockToast,
}));

vi.mock("react-router", async () => ({
  ...(await vi.importActual("react-router")),
  useNavigate: () => mockedNavigate,
  Navigate: ({ to }) => <p data-testid="redirect-destination">{to}</p>,
}));

describe("Consent briefing management pages", () => {
  const axiosMock = new AxiosMockAdapter(axios);
  const unlocked = {
    id: 7,
    ownerId: 42,
    createdAt: "2025-01-02T03:04:05Z",
    content: { title: "Unlocked research briefing" },
    betaTestMode: false,
    protocolReference: "HSC-42",
    locked: false,
    gameId: null,
  };
  const locked = {
    ...unlocked,
    id: 8,
    content: { title: "Attached briefing" },
    betaTestMode: true,
    locked: true,
    gameId: 12,
  };

  const draft = { ...unlocked, betaTestMode: true, protocolReference: null };

  const setup = () => {
    axiosMock.reset();
    mockedNavigate.mockClear();
    mockToast.mockClear();
    mockToast.error.mockClear();
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.instructorUser);
    axiosMock
      .onGet("/api/systemInfo")
      .reply(200, systemInfoFixtures.showingNeither);
    axiosMock.onGet("/api/game/all").reply(200, [
      { id: 11, name: "Bio Cows", consentBriefingId: null },
      { id: 12, name: "Chem Cows", consentBriefingId: 8 },
    ]);
  };

  const renderPage = (page, path = "/admin/consent-briefings") =>
    render(
      <QueryClientProvider
        client={
          new QueryClient({
            defaultOptions: { queries: { retry: false } },
          })
        }
      >
        <MemoryRouter initialEntries={[path]}>
          <Routes>
            {/* at /admin/... and, in the instructor view, /instructor/... */}
            <Route path="/:view/consent-briefings" element={page} />
            <Route path="/:view/consent-briefings/create" element={page} />
            <Route path="/:view/consent-briefings/:id/edit" element={page} />
            <Route path="/:view/consent-briefings/:id" element={page} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>,
    );

  test("lists owners and status and the games, and can show and duplicate a briefing that is in a game", async () => {
    setup();
    axiosMock
      .onGet("/api/consent-briefings")
      .reply(200, [
        locked,
        unlocked,
        { ...unlocked, id: 10, ownerId: 99, content: null },
        { ...locked, id: 6, ownerId: 99 },
        { ...locked, id: 5, ownerId: 99, gameId: 13 },
      ]);
    axiosMock
      .onPost("/api/consent-briefings/8/clone")
      .reply(200, { ...locked, id: 9, locked: false, betaTestMode: true });

    renderPage(<AdminConsentBriefingsPage />);

    expect(await screen.findAllByText("Attached briefing")).toHaveLength(3);
    // An instructor sees only their own, so there is no column for the owner.
    expect(
      screen.queryByRole("columnheader", { name: "Owner" }),
    ).not.toBeInTheDocument();
    expect(screen.queryByText("42")).not.toBeInTheDocument();
    for (const header of [
      "ID",
      "Title",
      "Created",
      "Status",
      "Game",
      "View",
      "Edit",
      "Duplicate",
      "Delete",
    ]) {
      expect(
        screen.getByRole("columnheader", { name: header }),
      ).toBeInTheDocument();
    }
    expect(
      screen.getByTestId("ConsentBriefingsTable-cell-row-0-col-id"),
    ).toHaveTextContent("8");
    expect(
      screen.getByTestId("ConsentBriefingsTable-cell-row-2-col-Title"),
    ).toBeEmptyDOMElement();
    const cell = (row, column) =>
      screen.getByTestId(`ConsentBriefingsTable-cell-row-${row}-col-${column}`);
    expect(cell(0, "Status")).toHaveTextContent(/^Beta testing$/);
    expect(cell(1, "Status")).toHaveTextContent(/^Approved \(HSC-42\)$/);
    await waitFor(() =>
      expect(cell(0, "Game")).toHaveTextContent(/^Chem Cows \(active\)$/),
    );
    expect(cell(1, "Game")).toHaveTextContent(/^None$/);
    // an earlier briefing of the same game, and one of a deleted game
    expect(cell(3, "Game")).toHaveTextContent(/^Chem Cows \(not active\)$/);
    expect(cell(4, "Game")).toHaveTextContent(/^Game 13 \(deleted\)$/);
    expect(
      screen.getByTestId("ConsentBriefingsTable-row-0-delete"),
    ).toHaveTextContent("In a game");
    expect(
      screen.getByTestId("ConsentBriefingsTable-row-1-edit"),
    ).toHaveAttribute("href", "/admin/consent-briefings/7/edit");
    expect(
      screen.getByRole("button", { name: "Create Consent Briefing" }),
    ).toHaveAttribute("href", "/admin/consent-briefings/create");
    for (const column of ["View", "Edit", "Duplicate", "Delete"]) {
      expect(
        screen.getByTestId(`ConsentBriefingsTable-cell-row-0-col-${column}`),
      ).toBeInTheDocument();
    }
    expect(
      screen.getByTestId("ConsentBriefingsTable-cell-row-0-col-createdAt"),
    ).not.toBeEmptyDOMElement();
    expect(
      screen.getByTestId("ConsentBriefingsTable-row-0-view"),
    ).toHaveAttribute("href", "/admin/consent-briefings/8");
    expect(
      screen.getByTestId("ConsentBriefingsTable-row-0-edit").textContent,
    ).toBe("In a game");

    const duplicateButton = screen.getByTestId(
      "ConsentBriefingsTable-row-0-duplicate",
    );
    fireEvent.click(duplicateButton);
    await waitFor(() => expect(axiosMock.history.post).toHaveLength(1));
    expect(axiosMock.history.post[0].url).toBe(
      "/api/consent-briefings/8/clone",
    );
    expect(mockedNavigate).toHaveBeenCalledWith("/admin/consent-briefings/9");
    expect(mockToast).toHaveBeenCalledWith(
      "Consent briefing duplicated. This is the copy.",
    );
  });

  test("unlocked briefings can be deleted after confirmation", async () => {
    setup();
    axiosMock.onGet("/api/consent-briefings").reply(200, [unlocked]);
    axiosMock
      .onDelete("/api/consent-briefings/7")
      .reply(200, { message: "Consent briefing deleted." });

    renderPage(<AdminConsentBriefingsPage />);

    fireEvent.click(
      await screen.findByTestId("ConsentBriefingsTable-row-0-delete"),
    );
    expect(
      await screen.findByTestId("ConsentBriefings-delete-modal"),
    ).toBeInTheDocument();
    fireEvent.click(screen.getByLabelText("Close"));
    await waitFor(() =>
      expect(
        screen.queryByTestId("ConsentBriefings-delete-modal"),
      ).not.toBeInTheDocument(),
    );

    fireEvent.click(screen.getByTestId("ConsentBriefingsTable-row-0-delete"));
    expect(
      await screen.findByTestId("ConsentBriefings-delete-modal"),
    ).toBeInTheDocument();
    fireEvent.click(screen.getByText("Cancel"));
    await waitFor(() =>
      expect(
        screen.queryByTestId("ConsentBriefings-delete-modal"),
      ).not.toBeInTheDocument(),
    );

    fireEvent.click(screen.getByTestId("ConsentBriefingsTable-row-0-delete"));
    fireEvent.click(screen.getByText("Delete briefing"));
    await waitFor(() => expect(axiosMock.history.delete).toHaveLength(1));
    expect(axiosMock.history.delete[0].url).toBe("/api/consent-briefings/7");
    await waitFor(() =>
      expect(mockToast).toHaveBeenCalledWith("Consent briefing deleted."),
    );
    await waitFor(() =>
      expect(
        screen.queryByTestId("ConsentBriefings-delete-modal"),
      ).not.toBeInTheDocument(),
    );
  });

  test("re-enables Duplicate when the API rejects a request", async () => {
    setup();
    axiosMock.onGet("/api/consent-briefings").reply(200, [locked]);
    axiosMock
      .onPost("/api/consent-briefings/8/clone")
      .reply(403, { message: "Not permitted" });

    renderPage(<AdminConsentBriefingsPage />);

    const duplicateButton = await screen.findByTestId(
      "ConsentBriefingsTable-row-0-duplicate",
    );
    fireEvent.click(duplicateButton);
    await waitFor(() => expect(axiosMock.history.post).toHaveLength(1));
    await waitFor(() =>
      expect(mockToast.error).toHaveBeenCalledWith("Not permitted"),
    );
    expect(
      screen.getByTestId("ConsentBriefingsTable-row-0-duplicate"),
    ).not.toBeDisabled();
  });

  test("keeps the create form available after the API rejects a briefing", async () => {
    setup();
    axiosMock
      .onPost("/api/consent-briefings")
      .reply(400, { message: "Invalid consent briefing" });

    renderPage(
      <AdminCreateConsentBriefingPage />,
      "/admin/consent-briefings/create",
    );
    fireEvent.change(await screen.findByTestId("ConsentBriefingForm-title"), {
      target: { value: "Rejected briefing" },
    });
    fireEvent.click(screen.getByTestId("ConsentBriefingForm-submit"));

    await waitFor(() => expect(axiosMock.history.post).toHaveLength(1));
    expect(screen.getByTestId("ConsentBriefingForm-title")).toHaveValue(
      "Rejected briefing",
    );
  });

  test("creates a briefing with live beta preview content", async () => {
    setup();
    axiosMock
      .onPost("/api/consent-briefings")
      .reply(200, { ...unlocked, id: 11, betaTestMode: true });

    renderPage(
      <AdminCreateConsentBriefingPage />,
      "/admin/consent-briefings/create",
    );

    const title = await screen.findByTestId("ConsentBriefingForm-title");
    expect(title).toHaveValue("");
    fireEvent.change(title, { target: { value: "New research briefing" } });
    expect(
      await screen.findByRole("heading", {
        level: 2,
        name: "New research briefing",
      }),
    ).toBeInTheDocument();
    expect(
      screen.getByTestId("ConsentBriefingView-beta-notice"),
    ).toBeInTheDocument();

    fireEvent.click(screen.getByTestId("ConsentBriefingForm-submit"));
    await waitFor(() => expect(axiosMock.history.post).toHaveLength(1));
    const submittedContent = JSON.parse(axiosMock.history.post[0].data);
    expect(axiosMock.history.post[0].url).toBe("/api/consent-briefings");
    expect(submittedContent.title).toBe("New research briefing");
    expect(submittedContent.element1).toEqual({
      text: "",
      notApplicable: false,
    });
    expect(await screen.findByTestId("redirect-destination")).toHaveTextContent(
      /^\/admin\/consent-briefings$/,
    );
    expect(mockToast).toHaveBeenCalledWith(
      "Consent briefing created in beta test mode.",
    );
    expect(
      screen.queryByTestId("ConsentBriefingForm-title"),
    ).not.toBeInTheDocument();
  });

  test("explains why a briefing that is in a game cannot be edited", async () => {
    setup();
    axiosMock.onGet("/api/consent-briefings/8").reply(200, locked);

    renderPage(
      <AdminEditConsentBriefingPage />,
      "/admin/consent-briefings/8/edit",
    );

    expect(
      await screen.findByText(/^This briefing is attached to a game, so it/),
    ).toBeInTheDocument();
    expect(
      screen.getByText(
        /To change it, or to use it in another game, duplicate it/,
      ),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "View briefing" }),
    ).toHaveAttribute("href", "/admin/consent-briefings/8");
  });

  test("does not render a form before the briefing has loaded", async () => {
    setup();
    axiosMock.onGet("/api/consent-briefings/7").reply(200, null);

    renderPage(
      <AdminEditConsentBriefingPage />,
      "/admin/consent-briefings/7/edit",
    );

    expect(
      await screen.findByRole("heading", { name: "Edit Consent Briefing" }),
    ).toBeInTheDocument();
    expect(
      screen.queryByTestId("ConsentBriefingForm-title"),
    ).not.toBeInTheDocument();
  });

  test("edit preview uses beta mode while the saved briefing remains approved", async () => {
    setup();
    axiosMock.onGet("/api/consent-briefings/7").reply(200, unlocked);

    renderPage(
      <AdminEditConsentBriefingPage />,
      "/admin/consent-briefings/7/edit",
    );

    const title = await screen.findByTestId("ConsentBriefingForm-title");
    expect(
      screen.getByTestId("ConsentBriefingView-beta-notice"),
    ).toBeInTheDocument();
    fireEvent.change(title, { target: { value: "Updated briefing" } });
    expect(
      await screen.findByRole("heading", {
        name: "Updated briefing",
        level: 2,
      }),
    ).toBeInTheDocument();
    expect(
      screen.getByTestId("ConsentBriefingView-beta-notice"),
    ).toBeInTheDocument();
  });

  test("warns that changing an approved briefing takes the approval away", async () => {
    const warning =
      "If you save changes, this briefing is no longer approved. An admin can approve it again once the Human Subjects Committee has approved the new text.";
    const confirm = vi.spyOn(window, "confirm").mockReturnValue(false);
    setup();
    axiosMock.onGet("/api/consent-briefings/7").reply(200, unlocked);
    axiosMock.onPut("/api/consent-briefings/7").reply(200, draft);

    renderPage(
      <AdminEditConsentBriefingPage />,
      "/admin/consent-briefings/7/edit",
    );
    const save = await screen.findByTestId("ConsentBriefingForm-submit");
    expect(screen.getByRole("alert")).toHaveTextContent(
      `${warning} To keep the approved text, duplicate the briefing, and edit the copy.`,
    );
    fireEvent.click(save);
    await waitFor(() =>
      expect(confirm).toHaveBeenCalledWith(`${warning} Continue?`),
    );
    expect(axiosMock.history.put).toHaveLength(0);

    confirm.mockReturnValue(true);
    fireEvent.click(save);
    await waitFor(() => expect(axiosMock.history.put).toHaveLength(1));
    confirm.mockRestore();
  });

  test("saves updated briefing content through the PUT endpoint", async () => {
    const confirm = vi.spyOn(window, "confirm");
    setup();
    axiosMock.onGet("/api/consent-briefings/7").reply(200, draft);
    axiosMock
      .onPut("/api/consent-briefings/7")
      .reply(200, { ...unlocked, betaTestMode: true });

    renderPage(
      <AdminEditConsentBriefingPage />,
      "/admin/consent-briefings/7/edit",
    );

    // it does not warn about a draft
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
    fireEvent.change(await screen.findByTestId("ConsentBriefingForm-title"), {
      target: { value: "Updated consent text" },
    });
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
    fireEvent.click(screen.getByTestId("ConsentBriefingForm-submit"));
    await waitFor(() => expect(axiosMock.history.put).toHaveLength(1));
    expect(JSON.parse(axiosMock.history.put[0].data).title).toBe(
      "Updated consent text",
    );
    expect(axiosMock.history.put[0].url).toBe("/api/consent-briefings/7");
    expect(await screen.findByTestId("redirect-destination")).toHaveTextContent(
      /^\/admin\/consent-briefings\/7$/,
    );
    expect(mockToast).toHaveBeenCalledWith(
      "Consent briefing updated. It is now in beta test mode.",
    );
    expect(confirm).not.toHaveBeenCalled();
    confirm.mockRestore();
    expect(
      screen.queryByTestId("ConsentBriefingForm-title"),
    ).not.toBeInTheDocument();
  });

  test("keeps the edit form available after the API rejects an update", async () => {
    setup();
    axiosMock.onGet("/api/consent-briefings/7").reply(200, draft);
    axiosMock
      .onPut("/api/consent-briefings/7")
      .reply(400, { message: "Invalid consent briefing" });

    renderPage(
      <AdminEditConsentBriefingPage />,
      "/admin/consent-briefings/7/edit",
    );
    const title = await screen.findByTestId("ConsentBriefingForm-title");
    fireEvent.change(title, { target: { value: "Rejected update" } });
    fireEvent.click(screen.getByTestId("ConsentBriefingForm-submit"));

    await waitFor(() => expect(axiosMock.history.put).toHaveLength(1));
    expect(screen.getByTestId("ConsentBriefingForm-title")).toHaveValue(
      "Rejected update",
    );
  });

  test("read-only view uses the saved beta state, and explains why the briefing is locked", async () => {
    setup();
    axiosMock.onGet("/api/consent-briefings/8").reply(200, locked);

    renderPage(<AdminViewConsentBriefingPage />, "/admin/consent-briefings/8");

    expect(await screen.findAllByText("Attached briefing")).toHaveLength(2);
    expect(
      screen.getByTestId("ConsentBriefingView-beta-notice"),
    ).toBeInTheDocument();
    expect(screen.getByRole("note")).toHaveTextContent(
      "This briefing is attached to a game, so it cannot be edited or deleted. That way, it stays the same as what the players of the game read. To change it, or to use it in another game, duplicate it.",
    );
    const expectedCreatedAt = new Intl.DateTimeFormat("en-US", {
      year: "numeric",
      month: "2-digit",
      day: "2-digit",
      hour: "numeric",
      minute: "2-digit",
      hour12: true,
    }).format(new Date(locked.createdAt));
    await waitFor(() =>
      expect(screen.getByText(/^ID: 8/)).toHaveTextContent(
        `ID: 8 · Created: ${expectedCreatedAt} · Game: Chem Cows (active)`,
      ),
    );
  });

  // See issue #508
  test("an admin sees the owner of each briefing, and can change it if it is in no game", async () => {
    setup();
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.adminUser);
    axiosMock.onGet("/api/admin/owners").reply(200, {
      people: [
        {
          id: 42,
          fullName: "Ines Instructor",
          email: "i@ucsb.edu",
          canOwn: true,
        },
      ],
      courses: {},
      games: {},
      briefings: { 5: 42, 7: 42, 8: 42 },
    });
    axiosMock
      .onGet("/api/consent-briefings")
      .reply(200, [locked, unlocked, { ...locked, id: 5, gameId: 13 }]);

    const { unmount } = renderPage(<AdminConsentBriefingsPage />);

    const owner = (row) =>
      screen.getByTestId(`ConsentBriefingsTable-cell-row-${row}-col-owner`);
    await waitFor(() =>
      expect(owner(0)).toHaveTextContent(
        /^Ines Instructor, the owner of game "Chem Cows"$/,
      ),
    );
    expect(
      screen.getByRole("columnheader", { name: "Owner" }),
    ).toBeInTheDocument();
    expect(owner(1)).toHaveTextContent(/^Ines InstructorChange$/);
    // its game was deleted, so there is no owner to follow
    expect(owner(2)).toHaveTextContent(/^Ines InstructorChange$/);
    expect(
      screen.getByRole("button", {
        name: "Change the owner of Unlocked research briefing",
      }),
    ).toBeInTheDocument();
    unmount();

    axiosMock.onGet("/api/consent-briefings/7").reply(200, unlocked);
    renderPage(<AdminViewConsentBriefingPage />, "/admin/consent-briefings/7");
    expect(
      await screen.findByRole("button", {
        name: "Change the owner of Unlocked research briefing",
      }),
    ).toBeInTheDocument();
    expect(screen.getByText(/^ID: 7/)).toHaveTextContent(
      /^ID: 7 · Owner: Ines InstructorChange · Created: .* · Game: None$/,
    );
  });

  test("only an admin has the buttons for the approval", async () => {
    setup();
    axiosMock.onGet("/api/consent-briefings/7").reply(200, unlocked);
    const { unmount } = renderPage(
      <AdminViewConsentBriefingPage />,
      "/admin/consent-briefings/7",
    );
    expect(await screen.findByTestId("BriefingApproval")).toHaveTextContent(
      /^Approved \(HSC-42\)\. .* needs a new approval\.$/,
    );
    unmount();

    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.adminUser);
    renderPage(<AdminViewConsentBriefingPage />, "/admin/consent-briefings/7");
    expect(
      await screen.findByRole("button", { name: "Take the approval away" }),
    ).toBeInTheDocument();
  });

  test("approved read-only view omits beta notice, and can be duplicated", async () => {
    setup();
    axiosMock
      .onGet("/api/consent-briefings/7")
      .reply(200, { ...unlocked, content: null, clonedFromId: 3 });
    axiosMock
      .onPost("/api/consent-briefings/7/clone")
      .reply(200, { ...unlocked, id: 12, betaTestMode: true });

    renderPage(<AdminViewConsentBriefingPage />, "/admin/consent-briefings/7");

    expect(
      await screen.findByRole("heading", { name: "Consent Briefing" }),
    ).toBeInTheDocument();
    expect(
      screen.queryByTestId("ConsentBriefingView-beta-notice"),
    ).not.toBeInTheDocument();
    expect(screen.getByText(/^ID: 7/)).toHaveTextContent(
      /^ID: 7 \(duplicated from 3\) · Created: .* · Game: None$/,
    );
    expect(screen.getByText("Edit")).toHaveAttribute(
      "href",
      "/admin/consent-briefings/7/edit",
    );

    fireEvent.click(screen.getByRole("button", { name: "Download" }));
    expect(screen.getByText("Word (.docx)")).toHaveAttribute(
      "href",
      "/api/consent-briefings/7/file?format=DOCX",
    );

    const duplicateButton = screen.getByText("Duplicate");
    fireEvent.click(duplicateButton);
    await waitFor(() => expect(axiosMock.history.post).toHaveLength(1));
    expect(mockedNavigate).toHaveBeenCalledWith("/admin/consent-briefings/12");
    expect(mockToast).toHaveBeenCalledWith(
      "Consent briefing duplicated. This is the copy.",
    );
  });

  // See issue #500
  describe("for an admin in the instructor view", () => {
    const setupAdmin = () => {
      setup();
      axiosMock
        .onGet("/api/currentUser")
        .reply(200, apiCurrentUserFixtures.adminUser);
      axiosMock.onGet("/api/admin/owners").reply(200, {
        people: [],
        courses: {},
        games: {},
        briefings: {},
      });
    };
    const urls = () => axiosMock.history.get.map(({ url }) => url);

    test("the list has only their own briefings, no owners, and links in that view", async () => {
      setupAdmin();
      axiosMock.onGet("/api/consent-briefings").reply(200, [locked, unlocked]);
      axiosMock
        .onPost("/api/consent-briefings/8/clone")
        .reply(200, { ...locked, id: 9, locked: false });

      renderPage(
        <AdminConsentBriefingsPage />,
        "/instructor/consent-briefings",
      );

      expect(await screen.findByText("Attached briefing")).toBeInTheDocument();
      await waitFor(() => expect(urls()).toContain("/api/currentUser"));
      expect(
        axiosMock.history.get
          .filter(({ url }) => url === "/api/consent-briefings")
          .map(({ params }) => params),
      ).toEqual([{ ownOnly: true }]);
      expect(
        screen.queryByRole("columnheader", { name: "Owner" }),
      ).not.toBeInTheDocument();
      expect(urls()).not.toContain("/api/admin/owners");
      expect(
        screen.getByTestId("ConsentBriefingsTable-row-0-view"),
      ).toHaveAttribute("href", "/instructor/consent-briefings/8");
      expect(
        screen.getByTestId("ConsentBriefingsTable-row-1-edit"),
      ).toHaveAttribute("href", "/instructor/consent-briefings/7/edit");
      expect(
        screen.getByRole("button", { name: "Create Consent Briefing" }),
      ).toHaveAttribute("href", "/instructor/consent-briefings/create");

      fireEvent.click(
        screen.getByTestId("ConsentBriefingsTable-row-0-duplicate"),
      );
      await waitFor(() =>
        expect(mockedNavigate).toHaveBeenCalledWith(
          "/instructor/consent-briefings/9",
        ),
      );
    });

    test("the view page has no owner and no approval buttons, and links in that view", async () => {
      setupAdmin();
      axiosMock.onGet("/api/consent-briefings/7").reply(200, unlocked);
      axiosMock
        .onPost("/api/consent-briefings/7/clone")
        .reply(200, { ...unlocked, id: 12, betaTestMode: true });

      renderPage(
        <AdminViewConsentBriefingPage />,
        "/instructor/consent-briefings/7",
      );

      expect(await screen.findByTestId("BriefingApproval")).toHaveTextContent(
        /^Approved \(HSC-42\)\. .* needs a new approval\.$/,
      );
      await waitFor(() => expect(urls()).toContain("/api/currentUser"));
      expect(
        screen.queryByRole("button", { name: "Take the approval away" }),
      ).not.toBeInTheDocument();
      expect(screen.getByText(/^ID: 7/)).toHaveTextContent(
        /^ID: 7 · Created: .* · Game: None$/,
      );
      expect(urls()).not.toContain("/api/admin/owners");
      expect(
        screen.getByRole("button", { name: "All Consent Briefings" }),
      ).toHaveAttribute("href", "/instructor/consent-briefings");
      expect(screen.getByText("Edit")).toHaveAttribute(
        "href",
        "/instructor/consent-briefings/7/edit",
      );

      fireEvent.click(screen.getByText("Duplicate"));
      await waitFor(() =>
        expect(mockedNavigate).toHaveBeenCalledWith(
          "/instructor/consent-briefings/12",
        ),
      );
    });

    test("after saving, the edit page goes back to the briefing in that view", async () => {
      setupAdmin();
      axiosMock.onGet("/api/consent-briefings/7").reply(200, draft);
      axiosMock
        .onPut("/api/consent-briefings/7")
        .reply(200, { ...unlocked, betaTestMode: true });

      renderPage(
        <AdminEditConsentBriefingPage />,
        "/instructor/consent-briefings/7/edit",
      );

      fireEvent.click(await screen.findByTestId("ConsentBriefingForm-submit"));
      expect(
        await screen.findByTestId("redirect-destination"),
      ).toHaveTextContent(/^\/instructor\/consent-briefings\/7$/);
    });

    test("a briefing that is in a game links to its view page in that view", async () => {
      setupAdmin();
      axiosMock.onGet("/api/consent-briefings/8").reply(200, locked);

      renderPage(
        <AdminEditConsentBriefingPage />,
        "/instructor/consent-briefings/8/edit",
      );

      expect(
        await screen.findByRole("button", { name: "View briefing" }),
      ).toHaveAttribute("href", "/instructor/consent-briefings/8");
    });

    test("after creating, the create page goes back to the list in that view", async () => {
      setupAdmin();
      axiosMock
        .onPost("/api/consent-briefings")
        .reply(200, { ...unlocked, id: 11, betaTestMode: true });

      renderPage(
        <AdminCreateConsentBriefingPage />,
        "/instructor/consent-briefings/create",
      );

      fireEvent.change(await screen.findByTestId("ConsentBriefingForm-title"), {
        target: { value: "New research briefing" },
      });
      fireEvent.click(screen.getByTestId("ConsentBriefingForm-submit"));
      expect(
        await screen.findByTestId("redirect-destination"),
      ).toHaveTextContent(/^\/instructor\/consent-briefings$/);
    });
  });

  test.each([
    [
      "list",
      <AdminConsentBriefingsPage key="list" />,
      "/admin/consent-briefings",
    ],
    [
      "view",
      <AdminViewConsentBriefingPage key="view" />,
      "/admin/consent-briefings/8",
    ],
  ])(
    "%s makes only one duplicate until a failed request completes",
    async (_name, page, path) => {
      setup();
      let rejectDuplicate;
      axiosMock.onGet("/api/consent-briefings").reply(200, [locked, unlocked]);
      axiosMock.onGet("/api/consent-briefings/8").reply(200, locked);
      axiosMock.onPost("/api/consent-briefings/8/clone").reply(
        () =>
          new Promise((resolve) => {
            rejectDuplicate = resolve;
          }),
      );
      renderPage(page, path);
      const buttons = await screen.findAllByRole("button", {
        name: "Duplicate",
      });
      fireEvent.click(buttons[0]);
      expect(buttons[0]).toBeDisabled();
      fireEvent.click(buttons[0]);
      await waitFor(() => {
        for (const button of screen.getAllByRole("button", {
          name: "Duplicate",
        })) {
          expect(button).toBeDisabled();
        }
      });
      fireEvent.click(screen.getAllByRole("button", { name: "Duplicate" })[0]);
      expect(axiosMock.history.post).toHaveLength(1);
      await act(async () =>
        rejectDuplicate([403, { message: "Not permitted" }]),
      );
      await waitFor(() => {
        for (const button of screen.getAllByRole("button", {
          name: "Duplicate",
        })) {
          expect(button).toBeEnabled();
        }
      });
      expect(mockedNavigate).not.toHaveBeenCalled();
      expect(mockToast.error).toHaveBeenCalledWith("Not permitted");
      axiosMock.onPost("/api/consent-briefings/8/clone").reply(200, {
        ...locked,
        id: 15,
        locked: false,
        betaTestMode: true,
      });
      fireEvent.click(screen.getAllByRole("button", { name: "Duplicate" })[0]);
      await waitFor(() => expect(axiosMock.history.post).toHaveLength(2));
      await waitFor(() =>
        expect(mockedNavigate).toHaveBeenCalledWith(
          "/admin/consent-briefings/15",
        ),
      );
    },
  );

  test.each([
    [
      "list",
      <AdminConsentBriefingsPage key="list" />,
      "/admin/consent-briefings",
      // with the parameters, which in the instructor view ask for only your own
      ["/api/consent-briefings", {}],
      [["/api/consent-briefings"], ["/api/consent-briefings"]],
    ],
    [
      "create",
      <AdminCreateConsentBriefingPage key="create" />,
      "/admin/consent-briefings/create",
      null,
      [["/api/consent-briefings"]],
    ],
    [
      "edit",
      <AdminEditConsentBriefingPage key="edit" />,
      "/admin/consent-briefings/7/edit",
      ["/api/consent-briefings/7"],
      [["/api/consent-briefings", "/api/consent-briefings/7"]],
    ],
    [
      "view",
      <AdminViewConsentBriefingPage key="view" />,
      "/admin/consent-briefings/7",
      ["/api/consent-briefings/7"],
      [["/api/consent-briefings"]],
    ],
  ])(
    "%s uses isolated query keys and invalidates the relevant briefing cache",
    async (_name, page, path, queryKey, invalidationKeys) => {
      setup();
      axiosMock.onGet("/api/consent-briefings").reply(200, []);
      axiosMock.onGet("/api/consent-briefings/7").reply(200, unlocked);
      const querySpy = vi.spyOn(backend, "useBackend");
      const mutationSpy = vi.spyOn(backend, "useBackendMutation");
      try {
        renderPage(page, path);
        expect(querySpy.mock.calls[0]?.[0]).toEqual(queryKey ?? undefined);
        expect(
          mutationSpy.mock.calls
            .slice(0, invalidationKeys.length)
            .map((call) => call[2]),
        ).toEqual(invalidationKeys);
      } finally {
        querySpy.mockRestore();
        mutationSpy.mockRestore();
      }
    },
  );
});

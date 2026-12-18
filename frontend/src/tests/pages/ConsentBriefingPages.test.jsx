import { fireEvent, render, screen, waitFor } from "@testing-library/react";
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

const mockedNavigate = vi.fn();

vi.mock("react-router", async () => ({
  ...(await vi.importActual("react-router")),
  useNavigate: () => mockedNavigate,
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
  };
  const locked = {
    ...unlocked,
    id: 8,
    content: { title: "Attached briefing" },
    betaTestMode: true,
    locked: true,
  };

  const setup = () => {
    axiosMock.reset();
    mockedNavigate.mockClear();
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.instructorUser);
    axiosMock
      .onGet("/api/systemInfo")
      .reply(200, systemInfoFixtures.showingNeither);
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
            <Route path="/admin/consent-briefings" element={page} />
            <Route path="/admin/consent-briefings/create" element={page} />
            <Route path="/admin/consent-briefings/:id/edit" element={page} />
            <Route path="/admin/consent-briefings/:id" element={page} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>,
    );

  test("lists owners and status and keeps locked briefing viewable and clonable", async () => {
    setup();
    axiosMock
      .onGet("/api/consent-briefings")
      .reply(200, [
        locked,
        unlocked,
        { ...unlocked, id: 10, ownerId: 99, content: null },
      ]);
    axiosMock
      .onPost("/api/consent-briefings/8/clone")
      .reply(200, { ...locked, id: 9, locked: false, betaTestMode: true });

    renderPage(<AdminConsentBriefingsPage />);

    expect(await screen.findByText("Attached briefing")).toBeInTheDocument();
    expect(screen.getAllByText("42")).toHaveLength(2);
    expect(
      screen.getByTestId("ConsentBriefingsTable-cell-row-0-col-createdAt"),
    ).not.toBeEmptyDOMElement();
    expect(screen.getByText("Beta testing")).toBeInTheDocument();
    expect(screen.getAllByText("Locked").length).toBeGreaterThan(0);
    expect(
      screen.getByTestId("ConsentBriefingsTable-row-0-view"),
    ).toHaveAttribute("href", "/admin/consent-briefings/8");
    expect(
      screen.getByTestId("ConsentBriefingsTable-row-0-edit").textContent,
    ).toBe("Locked");

    const cloneButton = screen.getByTestId("ConsentBriefingsTable-row-0-clone");
    fireEvent.click(cloneButton);
    expect(cloneButton).toBeDisabled();
    await waitFor(() => expect(axiosMock.history.post).toHaveLength(1));
    expect(axiosMock.history.post[0].url).toBe(
      "/api/consent-briefings/8/clone",
    );
    expect(mockedNavigate).toHaveBeenCalledWith(
      "/admin/consent-briefings/9/edit",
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
  });

  test("re-enables clone when the API rejects a clone request", async () => {
    setup();
    axiosMock.onGet("/api/consent-briefings").reply(200, [locked]);
    axiosMock
      .onPost("/api/consent-briefings/8/clone")
      .reply(403, { message: "Not permitted" });

    renderPage(<AdminConsentBriefingsPage />);

    const cloneButton = await screen.findByTestId(
      "ConsentBriefingsTable-row-0-clone",
    );
    fireEvent.click(cloneButton);
    expect(cloneButton).toBeDisabled();
    await waitFor(() => expect(axiosMock.history.post).toHaveLength(1));
    await waitFor(() => expect(cloneButton).not.toBeDisabled());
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
    expect(submittedContent.title).toBe("New research briefing");
    expect(submittedContent.element1).toEqual({
      text: "",
      notApplicable: false,
    });
  });

  test("shows the locked-version explanation when editing a locked briefing", async () => {
    setup();
    axiosMock.onGet("/api/consent-briefings/8").reply(200, locked);

    renderPage(
      <AdminEditConsentBriefingPage />,
      "/admin/consent-briefings/8/edit",
    );

    expect(
      await screen.findByText(/locked because it is attached to a game/i),
    ).toBeInTheDocument();
    expect(
      screen.getByText(/preserving its content keeps the consent version/i),
    ).toBeInTheDocument();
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

  test("saves updated briefing content through the PUT endpoint", async () => {
    setup();
    axiosMock.onGet("/api/consent-briefings/7").reply(200, unlocked);
    axiosMock
      .onPut("/api/consent-briefings/7")
      .reply(200, { ...unlocked, betaTestMode: true });

    renderPage(
      <AdminEditConsentBriefingPage />,
      "/admin/consent-briefings/7/edit",
    );

    fireEvent.change(await screen.findByTestId("ConsentBriefingForm-title"), {
      target: { value: "Updated consent text" },
    });
    fireEvent.click(screen.getByTestId("ConsentBriefingForm-submit"));
    await waitFor(() => expect(axiosMock.history.put).toHaveLength(1));
    expect(JSON.parse(axiosMock.history.put[0].data).title).toBe(
      "Updated consent text",
    );
  });

  test("keeps the edit form available after the API rejects an update", async () => {
    setup();
    axiosMock.onGet("/api/consent-briefings/7").reply(200, unlocked);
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

  test("read-only view uses the saved beta state and shows the locked explanation", async () => {
    setup();
    axiosMock.onGet("/api/consent-briefings/8").reply(200, locked);

    renderPage(<AdminViewConsentBriefingPage />, "/admin/consent-briefings/8");

    expect(await screen.findAllByText("Attached briefing")).toHaveLength(2);
    expect(
      screen.getByTestId("ConsentBriefingView-beta-notice"),
    ).toBeInTheDocument();
    expect(
      screen.getByText(/locked because it is attached to a game/i),
    ).toBeInTheDocument();
    expect(
      screen.getByText(/consent version associated with that game/i),
    ).toBeInTheDocument();
  });

  test("approved read-only view omits beta notice and supports clone", async () => {
    setup();
    axiosMock
      .onGet("/api/consent-briefings/7")
      .reply(200, { ...unlocked, content: null });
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
    expect(screen.getByText(/Unlocked/)).toBeInTheDocument();
    expect(screen.getByText("Edit")).toHaveAttribute(
      "href",
      "/admin/consent-briefings/7/edit",
    );

    const cloneButton = screen.getByText("Clone");
    fireEvent.click(cloneButton);
    expect(cloneButton).toBeDisabled();
    await waitFor(() => expect(axiosMock.history.post).toHaveLength(1));
    expect(mockedNavigate).toHaveBeenCalledWith(
      "/admin/consent-briefings/12/edit",
    );
  });
});

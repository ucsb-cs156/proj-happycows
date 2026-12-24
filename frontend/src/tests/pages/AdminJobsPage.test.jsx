import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "react-query";
import { MemoryRouter } from "react-router";
import axios from "axios";
import AxiosMockAdapter from "axios-mock-adapter";
import AdminJobsPage from "main/pages/AdminJobsPage";
import { apiCurrentUserFixtures } from "fixtures/currentUserFixtures";
import { systemInfoFixtures } from "fixtures/systemInfoFixtures";
import pagedJobsFixtures from "fixtures/pagedJobsFixtures";
import gameFixtures from "../../fixtures/gameFixtures";
import gamePlusFixtures from "fixtures/gamePlusFixtures";
import { vi } from "vitest";

const mockToast = vi.fn();
vi.mock("react-toastify", async () => {
  const originalModule = await vi.importActual("react-toastify");
  return {
    __esModule: true,
    ...originalModule,
    toast: (x) => mockToast(x),
  };
});

describe("AdminJobsPage tests", () => {
  let queryClient = new QueryClient();
  const axiosMock = new AxiosMockAdapter(axios);

  beforeEach(() => {
    queryClient = new QueryClient();
    axiosMock.reset();
    axiosMock.resetHistory();
    axiosMock
      .onGet("/api/systemInfo")
      .reply(200, systemInfoFixtures.showingNeither);
    axiosMock
      .onGet("/api/currentUser")
      .reply(200, apiCurrentUserFixtures.adminUser);
    axiosMock
      .onGet("/api/jobs/paginated")
      .reply(200, pagedJobsFixtures.onePage);

    // see: https://ucsb-cs156.github.io/topics/testing/testing_jest.html#hiding-the-wall-of-red
    vi.spyOn(console, "error");
    console.error.mockImplementation(() => null);
  });

  afterEach(() => {
    // see: https://ucsb-cs156.github.io/topics/testing/testing_jest.html#hiding-the-wall-of-red
    console.error.mockRestore();
  });

  test("renders without crashing", async () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminJobsPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );
    expect(await screen.findByText("Launch Jobs")).toBeInTheDocument();
    expect(await screen.findByText("Job Status")).toBeInTheDocument();

    expect(await screen.findByText("Test Job")).toBeInTheDocument();
    expect(
      await screen.findByText("Set Cow Health for a Specific Game"),
    ).toBeInTheDocument();
    expect(await screen.findByText("Update Cow Health")).toBeInTheDocument();
    expect(await screen.findByText("Milk The Cows")).toBeInTheDocument();
    expect(await screen.findByText("Instructor Report")).toBeInTheDocument();
    expect(screen.getByText("Record Game Stats")).toBeInTheDocument();
    expect(
      screen.queryByText(/The jobs that ran on one of your games/),
    ).not.toBeInTheDocument();
  });

  describe("for an instructor who is not an admin", () => {
    const launcherNames = () =>
      [...document.querySelectorAll(".accordion-header")].map(
        (header) => header.textContent,
      );

    const renderPageForInstructor = async () => {
      axiosMock
        .onGet("/api/currentUser")
        .reply(200, apiCurrentUserFixtures.instructorUser);
      axiosMock.onGet("/api/game/all").reply(200, gameFixtures.threeGame);
      axiosMock
        .onGet("/api/game/managedplus")
        .reply(200, [gamePlusFixtures.threeGamePlus[1]]);
      axiosMock
        .onGet("/api/jobs/mine/paginated")
        .reply(200, pagedJobsFixtures.emptyPage);

      render(
        <QueryClientProvider client={queryClient}>
          <MemoryRouter>
            <AdminJobsPage />
          </MemoryRouter>
        </QueryClientProvider>,
      );
      await screen.findByText(
        "The jobs that ran on one of your games, whoever started them. Jobs that run on every game, such as the nightly ones, are not listed.",
      );
    };

    test("offers only the jobs that work on a single game", async () => {
      await renderPageForInstructor();

      expect(launcherNames()).toEqual([
        "Set Cow Health for a Specific Game",
        "Update Cow Health",
        "Milk The Cows",
        "Instructor Report (for specific game)",
      ]);
      await waitFor(() =>
        expect(axiosMock.history.get.map((request) => request.url)).toContain(
          "/api/jobs/mine/paginated",
        ),
      );
    });

    test.each([
      ["SetCowHealthForm", "/api/jobs/launch/setcowhealth?gameID=2&health=100"],
      [
        "UpdateCowHealthForm",
        "/api/jobs/launch/updatecowhealthsinglegame?gameId=2",
      ],
      ["MilkTheCowsForm", "/api/jobs/launch/milkthecowjobsinglegame?gameId=2"],
      [
        "InstructorReportSpecificGameForm",
        "/api/jobs/launch/instructorreportsinglegame?gameId=2",
      ],
    ])("%s offers and uses only their own games", async (form, url) => {
      localStorage.clear();
      axiosMock.onPost(url).reply(200, { id: 1, status: "queued" });
      await renderPageForInstructor();

      const radio = await screen.findByTestId(`${form}-game-2`);
      expect(
        screen.getByTestId(`${form}-GameSelect-div`).children,
      ).toHaveLength(1);
      fireEvent.click(radio);
      fireEvent.click(screen.getByTestId(`${form}-Submit-Button`));

      await waitFor(() => expect(axiosMock.history.post.length).toBe(1));
      expect(axiosMock.history.post[0].url).toBe(url);
    });
  });

  describe("for an admin in the instructor view", () => {
    test("offers only the jobs on a single game, and only their own games and jobs", async () => {
      axiosMock.onGet("/api/game/all").reply(200, gameFixtures.threeGame);
      axiosMock
        .onGet("/api/game/managedplus")
        .reply(200, [gamePlusFixtures.threeGamePlus[1]]);
      axiosMock
        .onGet("/api/jobs/mine/paginated")
        .reply(200, pagedJobsFixtures.emptyPage);

      render(
        <QueryClientProvider client={queryClient}>
          <MemoryRouter initialEntries={["/instructor/jobs"]}>
            <AdminJobsPage />
          </MemoryRouter>
        </QueryClientProvider>,
      );

      expect(
        await screen.findByText(/The jobs that ran on one of your games/),
      ).toBeInTheDocument();
      expect(
        [...document.querySelectorAll(".accordion-header")].map(
          (header) => header.textContent,
        ),
      ).toEqual([
        "Set Cow Health for a Specific Game",
        "Update Cow Health",
        "Milk The Cows",
        "Instructor Report (for specific game)",
      ]);
      expect(
        await screen.findByTestId("SetCowHealthForm-game-2"),
      ).toBeInTheDocument();
      await waitFor(() =>
        expect(axiosMock.history.get.map((request) => request.url)).toContain(
          "/api/jobs/mine/paginated",
        ),
      );
      const urls = axiosMock.history.get.map((request) => request.url);
      expect(urls).not.toContain("/api/game/all");
      expect(urls).not.toContain("/api/jobs/paginated");
      expect(
        axiosMock.history.get
          .filter((request) => request.url === "/api/game/managedplus")
          .map((request) => request.params),
      ).toContainEqual({ ownOnly: true });
    });
  });

  test("user can submit a test job", async () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminJobsPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByText("Test Job")).toBeInTheDocument();

    const testJobButton = screen.getByText("Test Job");
    expect(testJobButton).toBeInTheDocument();
    testJobButton.click();

    expect(await screen.findByTestId("TestJobForm-fail")).toBeInTheDocument();

    const sleepMsInput = screen.getByTestId("TestJobForm-sleepMs");
    const submitButton = screen.getByTestId("TestJobForm-Submit-Button");

    expect(sleepMsInput).toBeInTheDocument();
    expect(submitButton).toBeInTheDocument();

    fireEvent.change(sleepMsInput, { target: { value: "0" } });
    submitButton.click();

    await waitFor(() => expect(axiosMock.history.post.length).toBe(1));

    expect(axiosMock.history.post[0].url).toBe(
      "/api/jobs/launch/testjob?fail=false&sleepMs=0",
    );

    expect(mockToast).toHaveBeenCalledWith("Submitted job: Test Job");
  });

  test("user can submit a set cow health job", async () => {
    axiosMock.onGet("/api/game/all").reply(200, gameFixtures.threeGame);

    const getItemSpy = vi.spyOn(Storage.prototype, "getItem");
    getItemSpy.mockImplementation(() => null);

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminJobsPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const setCowHealthButton = await screen.findByText(
      "Set Cow Health for a Specific Game",
    );
    expect(setCowHealthButton).toBeInTheDocument();
    setCowHealthButton.click();

    const gameRadio = await screen.findByTestId("SetCowHealthForm-game-1");
    expect(gameRadio).toBeInTheDocument();
    fireEvent.click(gameRadio);

    const healthInput = screen.getByTestId("SetCowHealthForm-healthValue");
    const submitButton = screen.getByTestId("SetCowHealthForm-Submit-Button");

    expect(healthInput).toBeInTheDocument();
    expect(submitButton).toBeInTheDocument();

    fireEvent.change(healthInput, { target: { value: "10" } });
    submitButton.click();

    await waitFor(() => {
      expect(axiosMock.history.post[0].url).toBe(
        `/api/jobs/launch/setcowhealth?gameID=1&health=10`,
      );
    });

    expect(mockToast).toHaveBeenCalledWith(
      `Submitted Job: Set Cow Health (Game: Anika's Game, Health: 10)`,
    );
  });

  test("user can submit update cow health job", async () => {
    axiosMock.onGet("/api/game/all").reply(200, gameFixtures.threeGame);

    const getItemSpy = vi.spyOn(Storage.prototype, "getItem");
    getItemSpy.mockImplementation(() => null);

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminJobsPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByText("Update Cow Health")).toBeInTheDocument();

    const UpdateCowHealthJobButton = screen.getByText("Update Cow Health");
    expect(UpdateCowHealthJobButton).toBeInTheDocument();
    UpdateCowHealthJobButton.click();

    const gameRadio = await screen.findByTestId("UpdateCowHealthForm-game-1");
    expect(gameRadio).toBeInTheDocument();
    fireEvent.click(gameRadio);

    const submitButton = screen.getByTestId(
      "UpdateCowHealthForm-Submit-Button",
    );

    expect(submitButton).toBeInTheDocument();

    submitButton.click();

    await waitFor(() => {
      expect(axiosMock.history.post[0].url).toBe(
        `/api/jobs/launch/updatecowhealthsinglegame?gameId=1`,
      );
    });

    expect(mockToast).toHaveBeenCalledWith(
      `Submitted Job: Update Cow Health (Game: Anika's Game)`,
    );
  });

  test("user can submit update cow health job for all game", async () => {
    axiosMock.onGet("/api/game/all").reply(200, gameFixtures.threeGame);

    const getItemSpy = vi.spyOn(Storage.prototype, "getItem");
    getItemSpy.mockImplementation(() => null);

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminJobsPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByText("Update Cow Health")).toBeInTheDocument();

    const UpdateCowHealthJobButton = screen.getByText("Update Cow Health");
    expect(UpdateCowHealthJobButton).toBeInTheDocument();
    UpdateCowHealthJobButton.click();

    const gameRadio = await screen.findByTestId("UpdateCowHealthForm-game-0");
    expect(gameRadio).toBeInTheDocument();
    fireEvent.click(gameRadio);

    const submitButton = screen.getByTestId(
      "UpdateCowHealthForm-Submit-Button",
    );

    expect(submitButton).toBeInTheDocument();

    submitButton.click();

    await waitFor(() => {
      expect(axiosMock.history.post[0].url).toBe(
        `/api/jobs/launch/updatecowhealth`,
      );
    });

    expect(mockToast).toHaveBeenCalledWith(`Submitted Job: Update Cow Health`);
  });

  test("user can submit milk the cows job", async () => {
    axiosMock.onGet("/api/game/all").reply(200, gameFixtures.threeGame);

    const getItemSpy = vi.spyOn(Storage.prototype, "getItem");
    getItemSpy.mockImplementation(() => null);

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminJobsPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByText("Milk The Cows")).toBeInTheDocument();

    const MilkTheCowsJobButton = screen.getByText("Milk The Cows");
    expect(MilkTheCowsJobButton).toBeInTheDocument();
    MilkTheCowsJobButton.click();

    const gameRadio = await screen.findByTestId("MilkTheCowsForm-game-1");
    expect(gameRadio).toBeInTheDocument();
    fireEvent.click(gameRadio);

    const submitButton = screen.getByTestId("MilkTheCowsForm-Submit-Button");
    expect(submitButton).toBeInTheDocument();
    submitButton.click();

    await waitFor(() => {
      expect(axiosMock.history.post[0].url).toBe(
        `/api/jobs/launch/milkthecowjobsinglegame?gameId=1`,
      );
    });

    expect(mockToast).toHaveBeenCalledWith(
      `Submitted Job: Milk The Cows! (Game: Anika's Game)`,
    );
  });

  test("user can submit milk the cows job for all game", async () => {
    axiosMock.onGet("/api/game/all").reply(200, gameFixtures.threeGame);

    const getItemSpy = vi.spyOn(Storage.prototype, "getItem");
    getItemSpy.mockImplementation(() => null);

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminJobsPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByText("Milk The Cows")).toBeInTheDocument();

    const MilkTheCowsJobButton = screen.getByText("Milk The Cows");
    expect(MilkTheCowsJobButton).toBeInTheDocument();
    MilkTheCowsJobButton.click();

    const gameRadio = await screen.findByTestId("MilkTheCowsForm-game-0");
    expect(gameRadio).toBeInTheDocument();
    fireEvent.click(gameRadio);

    const submitButton = screen.getByTestId("MilkTheCowsForm-Submit-Button");
    expect(submitButton).toBeInTheDocument();
    submitButton.click();

    await waitFor(() => {
      expect(axiosMock.history.post[0].url).toBe(
        `/api/jobs/launch/milkthecowjob`,
      );
    });

    expect(mockToast).toHaveBeenCalledWith("Submitted Job: Milk The Cows!");
  });

  test("user can submit instructor report job", async () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminJobsPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByText("Instructor Report")).toBeInTheDocument();

    const InstructorReportJobButton = screen.getByText("Instructor Report");
    expect(InstructorReportJobButton).toBeInTheDocument();
    InstructorReportJobButton.click();

    const submitButton = screen.getByTestId("InstructorReport-Submit-Button");

    expect(submitButton).toBeInTheDocument();
    submitButton.click();

    await waitFor(() => expect(axiosMock.history.post.length).toBe(1));

    expect(axiosMock.history.post[0].url).toBe(
      "/api/jobs/launch/instructorreport",
    );

    await waitFor(() => {
      expect(mockToast).toHaveBeenCalledWith(
        "Submitted Job: Instructor Report",
      );
    });
  });

  test("user can submit instructor report (specific game) job", async () => {
    // arrange
    axiosMock.onGet("/api/game/all").reply(200, gameFixtures.threeGame);

    // act
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminJobsPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    // assert
    const label = "Instructor Report (for specific game)";
    expect(await screen.findByText(label)).toBeInTheDocument();

    const InstructorReportJobButton = screen.getByText(label);
    expect(InstructorReportJobButton).toBeInTheDocument();
    InstructorReportJobButton.click();

    await waitFor(() =>
      expect(
        screen.queryByText("There are no games on which to run this job."),
      ).not.toBeInTheDocument(),
    );

    const submitButton = await screen.findByTestId(
      "InstructorReportSpecificGameForm-Submit-Button",
    );
    expect(submitButton).toBeInTheDocument();
    submitButton.click();

    await waitFor(() => expect(axiosMock.history.post.length).toBe(1));

    await waitFor(() => {
      expect(axiosMock.history.post[0].url).toBe(
        `/api/jobs/launch/instructorreportsinglegame?gameId=5`,
      );
    });

    await waitFor(() => {
      expect(mockToast).toHaveBeenCalledWith(
        "Submitted Job: Instructor Report (Specific Game)",
      );
    });
  });

  test("user can submit record game stats job", async () => {
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <AdminJobsPage />
        </MemoryRouter>
      </QueryClientProvider>,
    );

    expect(await screen.findByText("Record Game Stats")).toBeInTheDocument();

    const recordGameStatsButton = screen.getByText("Record Game Stats");
    expect(recordGameStatsButton).toBeInTheDocument();
    recordGameStatsButton.click();

    const submitButton = await screen.findByTestId(
      "RecordGameStatsForm-Submit-Button",
    );
    expect(submitButton).toBeInTheDocument();
    submitButton.click();

    await waitFor(() => expect(axiosMock.history.post.length).toBe(1));

    expect(axiosMock.history.post[0].url).toBe(
      "/api/jobs/launch/recordgamestats",
    );

    expect(mockToast).toHaveBeenCalledWith("Submitted Job: Record Game Stats");
  });
});

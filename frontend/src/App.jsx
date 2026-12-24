import { BrowserRouter, Routes, Route } from "react-router";
import { useEffect, useRef } from "react";
import { useBackendMutation } from "main/utils/useBackend";
import HomePage from "main/pages/HomePage";
import LoadingPage from "main/pages/LoadingPage";
import LoginPage from "main/pages/LoginPage";
import ProfilePage from "main/pages/ProfilePage";
import DashboardPage from "main/pages/DashboardPage";

import "bootstrap/dist/css/bootstrap.css";
import "react-toastify/dist/ReactToastify.css";

import AdminUsersPage from "main/pages/AdminUsersPage";
import AdminBannedWordsPage from "main/pages/AdminBannedWordsPage";
import AdminJobsPage from "main/pages/AdminJobsPage";
import AdminJobLogPage from "main/pages/AdminJobLogPage";
import AdminCreateGamePage from "main/pages/AdminCreateGamePage";
import AdminViewReportPage from "main/pages/AdminViewReportPage";
import AdminCoursesIndexPage from "main/pages/AdminCoursesIndexPage";
import AdminCoursesCreatePage from "main/pages/AdminCoursesCreatePage";
import AdminCoursesEditPage from "main/pages/AdminCoursesEditPage";
import AdminEditGamePage from "main/pages/AdminEditGamePage";
import AdminListGamePageV2 from "main/pages/AdminListGamePageV2";
import InstructorAdminShowPage from "main/pages/InstructorAdminShowPage";
import AdminChatPage from "main/pages/AdminChatPage";
import AdminReportsPage from "main/pages/AdminReportsPage";
import AdminGameConsentBriefingsPage from "main/pages/AdminGameConsentBriefingsPage";
import AdminResearchDataPage from "main/pages/AdminResearchDataPage";
import {
  canManageCourses,
  hasRole,
  useCurrentUser,
} from "main/utils/currentUser";
import PlayPage from "main/pages/PlayPage";
import NotFoundPage from "main/pages/NotFoundPage";
import AdminViewPlayPage from "main/pages/AdminViewPlayPage";
import AdminFarmerActivityPage from "main/pages/AdminFarmerActivityPage";
import AdminGameActivityPage from "main/pages/AdminGameActivityPage";
import AdminAnnouncementsPage from "main/pages/AdminAnnouncementsPage";
import AdminCreateAnnouncementsPage from "main/pages/AdminCreateAnnouncementsPage";
import AdminEditAnnouncementsPage from "main/pages/AdminEditAnnouncementsPage";
import DeveloperPage from "main/pages/DeveloperPage";
import ChatHistoryPage from "main/pages/ChatHistoryPage";
import AdminConsentBriefingsPage from "main/pages/AdminConsentBriefingsPage";
import AdminCreateConsentBriefingPage from "main/pages/AdminCreateConsentBriefingPage";
import AdminEditConsentBriefingPage from "main/pages/AdminEditConsentBriefingPage";
import AdminViewConsentBriefingPage from "main/pages/AdminViewConsentBriefingPage";
import GameConsentBriefingPage from "main/pages/GameConsentBriefingPage";
import MyConsentDecisionPage from "main/pages/MyConsentDecisionPage";

function App() {
  const { data: currentUser } = useCurrentUser();

  const adminRoutes = hasRole(currentUser, "ROLE_ADMIN") ? (
    <>
      <Route path="/admin/users" element={<AdminUsersPage />} />
      <Route
        path="/admin/researchdata/:gameId"
        element={<AdminResearchDataPage />}
      />
      <Route path="/developer" element={<DeveloperPage />} />
      <Route path="/chat/:gameId" element={<ChatHistoryPage />} />
    </>
  ) : null;

  // The pages for managing games, courses, consent briefings, jobs and
  // reports, for admins and instructors. Instructors manage only their own
  // (#437, #439), and the backend refuses them anything else. Each page is at
  // /admin/... and at /instructor/..., where an admin sees only their own
  // things, as an instructor does (#500).
  const managementPages = [
    ["jobs", AdminJobsPage],
    ["jobs/logs/:id", AdminJobLogPage],
    ["reports", AdminReportsPage],
    ["report/:reportId", AdminViewReportPage],
    ["creategame", AdminCreateGamePage],
    ["listgamev2", AdminListGamePageV2],
    ["editgame/:id", AdminEditGamePage],
    ["chat/:gameId", AdminChatPage],
    // one list for every game; instructors can change it too (#498)
    ["bannedwords", AdminBannedWordsPage],
    ["dashboard/:id", DashboardPage],
    ["play/:gameId/user/:userId", AdminViewPlayPage],
    ["farmeractivity/:gameId/user/:userId", AdminFarmerActivityPage],
    ["gameactivity/:gameId", AdminGameActivityPage],
    ["game-consent-briefings/:gameId", AdminGameConsentBriefingsPage],
    ["announcements/:gameId", AdminAnnouncementsPage],
    ["announcements/:gameId/create", AdminCreateAnnouncementsPage],
    ["announcements/:gameId/edit/:announcementId", AdminEditAnnouncementsPage],
    ["listcourses", AdminCoursesIndexPage],
    ["createcourses", AdminCoursesCreatePage],
    ["editcourses/:id", AdminCoursesEditPage],
    ["courses/:id", InstructorAdminShowPage],
    ["consent-briefings", AdminConsentBriefingsPage],
    ["consent-briefings/create", AdminCreateConsentBriefingPage],
    ["consent-briefings/:id/edit", AdminEditConsentBriefingPage],
    ["consent-briefings/:id", AdminViewConsentBriefingPage],
  ];
  const managementRoutes = canManageCourses(currentUser)
    ? ["/admin/", "/instructor/"].flatMap((prefix) =>
        managementPages.map(([path, Page]) => (
          <Route key={prefix + path} path={prefix + path} element={<Page />} />
        )),
      )
    : null;

  const userRoutes = hasRole(currentUser, "ROLE_USER") ? (
    <>
      <Route path="/profile" element={<ProfilePage />} />
      <Route
        path="/profile/consent/:gameId"
        element={<MyConsentDecisionPage />}
      />
      <Route path="/dashboard/:gameId" element={<DashboardPage />} />
      <Route path="/play/:gameId" element={<PlayPage />} />
      <Route
        path="/game/:gameId/consent-briefing"
        element={<GameConsentBriefingPage />}
      />
      <Route path="/chat/:gameId" element={<ChatHistoryPage />} />
    </>
  ) : null;

  const homeRoute =
    hasRole(currentUser, "ROLE_ADMIN") || hasRole(currentUser, "ROLE_USER") ? (
      <Route path="/" element={<HomePage />} />
    ) : (
      <Route path="/" element={<LoginPage />} />
    );

  /*  Display the LoadingPage while awaiting currentUser 
      response to prevent the NotFoundPage from displaying */
  const updateLastOnlineMutation = useBackendMutation(
    () => ({ method: "POST", url: "/api/currentUser/last-online" }),
    {},
  );

  const updatedOnlineOnMount = useRef(false);

  useEffect(() => {
    if (currentUser && currentUser.loggedIn) {
      if (!updatedOnlineOnMount.current) {
        updatedOnlineOnMount.current = true;
        updateLastOnlineMutation.mutate();
      }

      const interval = setInterval(() => {
        updateLastOnlineMutation.mutate();
      }, 60000);

      return () => {
        clearInterval(interval);
      };
    }
  }, [currentUser, updateLastOnlineMutation]);

  return (
    <BrowserRouter>
      {currentUser?.initialData ? (
        <LoadingPage />
      ) : (
        <Routes>
          {homeRoute}
          {adminRoutes}
          {managementRoutes}
          {userRoutes}
          <Route path="*" element={<NotFoundPage />} />
        </Routes>
      )}
    </BrowserRouter>
  );
}

export default App;

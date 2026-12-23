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

  const gameRoutes = canManageCourses(currentUser) ? (
    <>
      <Route path="/admin/jobs" element={<AdminJobsPage />} />
      <Route path="/admin/jobs/logs/:id" element={<AdminJobLogPage />} />
      <Route path="/admin/reports" element={<AdminReportsPage />} />
      <Route path="/admin/report/:reportId" element={<AdminViewReportPage />} />
      <Route path="/admin/creategame" element={<AdminCreateGamePage />} />
      <Route path="/admin/listgamev2" element={<AdminListGamePageV2 />} />
      <Route path="/admin/editgame/:id" element={<AdminEditGamePage />} />
      <Route path="/admin/chat/:gameId" element={<AdminChatPage />} />
      {/* one list for every game; instructors can change it too (#498) */}
      <Route path="/admin/bannedwords" element={<AdminBannedWordsPage />} />
      <Route path="/admin/dashboard/:id" element={<DashboardPage />} />
      <Route
        path="/admin/play/:gameId/user/:userId"
        element={<AdminViewPlayPage />}
      />
      <Route
        path="/admin/farmeractivity/:gameId/user/:userId"
        element={<AdminFarmerActivityPage />}
      />
      <Route
        path="/admin/gameactivity/:gameId"
        element={<AdminGameActivityPage />}
      />
      <Route
        path="/admin/game-consent-briefings/:gameId"
        element={<AdminGameConsentBriefingsPage />}
      />
      <Route
        path="/admin/announcements/:gameId"
        element={<AdminAnnouncementsPage />}
      />
      <Route
        path="/admin/announcements/:gameId/create"
        element={<AdminCreateAnnouncementsPage />}
      />
      <Route
        path="/admin/announcements/:gameId/edit/:announcementId"
        element={<AdminEditAnnouncementsPage />}
      />
    </>
  ) : null;

  // Admins can manage every course, and instructors their own (#437). The
  // backend refuses an instructor anything about a course they do not own.
  const courseRoutes = canManageCourses(currentUser) ? (
    <>
      <Route path="/admin/listcourses" element={<AdminCoursesIndexPage />} />
      <Route path="/admin/createcourses" element={<AdminCoursesCreatePage />} />
      <Route path="/admin/editcourses/:id" element={<AdminCoursesEditPage />} />
      <Route path="/admin/courses/:id" element={<InstructorAdminShowPage />} />
    </>
  ) : null;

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

  const consentBriefingRoutes =
    hasRole(currentUser, "ROLE_ADMIN") ||
    hasRole(currentUser, "ROLE_INSTRUCTOR") ? (
      <>
        <Route
          path="/admin/consent-briefings"
          element={<AdminConsentBriefingsPage />}
        />
        <Route
          path="/admin/consent-briefings/create"
          element={<AdminCreateConsentBriefingPage />}
        />
        <Route
          path="/admin/consent-briefings/:id/edit"
          element={<AdminEditConsentBriefingPage />}
        />
        <Route
          path="/admin/consent-briefings/:id"
          element={<AdminViewConsentBriefingPage />}
        />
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
          {gameRoutes}
          {courseRoutes}
          {userRoutes}
          {consentBriefingRoutes}
          <Route path="*" element={<NotFoundPage />} />
        </Routes>
      )}
    </BrowserRouter>
  );
}

export default App;

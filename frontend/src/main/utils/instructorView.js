import { useLocation } from "react-router";
import {
  hasRole,
  isInstructorOnly,
  useCurrentUser,
} from "main/utils/currentUser";

const INSTRUCTOR_PREFIX = "/instructor/";
const ADMIN_PREFIX = "/admin/";

/**
 * The instructor view (#500) shows only your own games, courses, briefings,
 * jobs and reports, without the controls that only admins have. An admin gets
 * it from the Instructor menu, at the addresses that start with /instructor/.
 * An instructor who is not an admin always gets it, at either address.
 */
export function useInstructorView() {
  const { pathname } = useLocation();
  const { data: currentUser } = useCurrentUser();
  return (
    pathname.startsWith(INSTRUCTOR_PREFIX) || isInstructorOnly(currentUser)
  );
}

/**
 * Whether the controls that only admins have are shown: for an admin, but not
 * in the instructor view.
 */
export function useAdminView() {
  const instructorView = useInstructorView();
  const { data: currentUser } = useCurrentUser();
  return hasRole(currentUser, "ROLE_ADMIN") && !instructorView;
}

/**
 * Returns a function that gives the address of a page in the view that this
 * page is in: on a page under /instructor/, an address under /admin/ becomes
 * the same address under /instructor/, so that following links stays in the
 * instructor view. Elsewhere, addresses stay as they are.
 */
export function useViewPath() {
  const { pathname } = useLocation();
  return (path) =>
    pathname.startsWith(INSTRUCTOR_PREFIX) && path.startsWith(ADMIN_PREFIX)
      ? INSTRUCTOR_PREFIX + path.substring(ADMIN_PREFIX.length)
      : path;
}

/**
 * The parameters that ask the server for only your own things in the
 * instructor view. For an instructor, their own things are the ones that they
 * can manage anyway; for an admin, they aren't everything.
 */
export function useOwnOnlyParams() {
  return useInstructorView() ? { ownOnly: true } : {};
}

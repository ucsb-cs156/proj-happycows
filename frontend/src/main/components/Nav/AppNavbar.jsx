import { Button, Container, Nav, Navbar, NavDropdown } from "react-bootstrap";
import { Link } from "react-router";
import { canManageCourses, hasRole } from "main/utils/currentUser";
import AppNavbarLocalhost from "main/components/Nav/AppNavbarLocalhost";

// A menu item that changes the page without loading it again (#326). Its
// eventKey lets the Navbar close the menu of a narrow screen when it is
// chosen (collapseOnSelect): without a key, Nav does not pass the choice on.
const MenuItem = ({ to, children }) => (
  <NavDropdown.Item as={Link} to={to} eventKey={to}>
    {children}
  </NavDropdown.Item>
);

export default function AppNavbar({
  currentUser,
  systemInfo,
  doLogout,
  currentUrl = window.location.href,
}) {
  var oauthLogin = systemInfo?.oauthLogin || "/oauth2/authorization/google";
  return (
    <>
      {(currentUrl.startsWith("http://localhost:3000") ||
        currentUrl.startsWith("http://127.0.0.1:3000")) && (
        <AppNavbarLocalhost url={currentUrl} />
      )}
      <Navbar
        // A link changes the page without loading it again, so the menu of a
        // narrow screen must be closed when one of its items is chosen (#326)
        collapseOnSelect
        expand="xl"
        variant="dark"
        bg="dark"
        sticky="top"
        // so that a printed page, such as a consent record, shows only the page
        className="d-print-none"
        data-testid="AppNavbar"
      >
        <Container>
          <Navbar.Brand
            as={Link}
            to="/"
            style={
              // Stryker disable all : don't mutation test CSS
              {
                fontFamily: "Rye",
              }
              // Stryker restore all
            }
          >
            Happy Cows
          </Navbar.Brand>

          <Navbar.Toggle />

          <Nav className="me-auto">
            {systemInfo?.springH2ConsoleEnabled && (
              <>
                <Nav.Link href="/h2-console">H2Console</Nav.Link>
              </>
            )}
            {systemInfo?.showSwaggerUILink && (
              <>
                <Nav.Link href="/swagger-ui/index.html">Swagger</Nav.Link>
              </>
            )}
          </Nav>

          <>
            {/* be sure that each NavDropdown has a unique id and data-testid  */}
          </>

          <Navbar.Collapse className="justify-content-between">
            <Nav className="mr-auto">
              {hasRole(currentUser, "ROLE_ADMIN") && (
                <NavDropdown
                  title="Admin"
                  id="appnavbar-admin-dropdown"
                  data-testid="appnavbar-admin-dropdown"
                >
                  <MenuItem to="/admin/creategame">Create Game</MenuItem>
                  <MenuItem to="/admin/listgamev2">List Games</MenuItem>
                  <MenuItem to="/admin/listcourses">Courses</MenuItem>
                  <MenuItem to="/admin/consent-briefings">
                    Consent Briefings
                  </MenuItem>
                  <MenuItem to="/admin/users">Users</MenuItem>
                  <MenuItem to="/admin/bannedwords">Banned Words</MenuItem>
                  <MenuItem to="/admin/jobs">Manage Jobs</MenuItem>
                  <MenuItem to="/admin/reports">Instructor Reports</MenuItem>
                  <MenuItem to="/developer">Developer Info</MenuItem>
                </NavDropdown>
              )}
              {/* Only your own things, for an admin too (#500) */}
              {canManageCourses(currentUser) && (
                <NavDropdown
                  title="Instructor"
                  id="appnavbar-instructor-dropdown"
                  data-testid="appnavbar-instructor-dropdown"
                >
                  <MenuItem to="/instructor/creategame">Create Game</MenuItem>
                  <MenuItem to="/instructor/listgamev2">List Games</MenuItem>
                  <MenuItem to="/instructor/listcourses">Courses</MenuItem>
                  <MenuItem to="/instructor/consent-briefings">
                    Consent Briefings
                  </MenuItem>
                  <MenuItem to="/instructor/bannedwords">Banned Words</MenuItem>
                  <MenuItem to="/instructor/jobs">Manage Jobs</MenuItem>
                  <MenuItem to="/instructor/reports">
                    Instructor Reports
                  </MenuItem>
                </NavDropdown>
              )}
            </Nav>

            <Nav className="ml-auto">
              {currentUser && currentUser.loggedIn ? (
                <>
                  <Navbar.Text className="me-3" as={Link} to="/profile">
                    Welcome, {currentUser.root.user.email}
                  </Navbar.Text>
                  <Button
                    onClick={
                      doLogout
                    } /*Stryker disable next-line all : don't mutation test CSS*/
                    style={{ fontFamily: "Rye" }}
                  >
                    Log Out
                  </Button>
                </>
              ) : (
                <Button
                  href={oauthLogin}
                  /*Stryker disable next-line all : don't mutation test CSS*/
                  style={{ fontFamily: "Rye" }}
                >
                  Log In
                </Button>
              )}
            </Nav>
          </Navbar.Collapse>
        </Container>
      </Navbar>
    </>
  );
}

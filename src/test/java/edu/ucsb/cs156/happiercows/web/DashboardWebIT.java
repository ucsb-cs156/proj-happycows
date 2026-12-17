package edu.ucsb.cs156.happiercows.web;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import edu.ucsb.cs156.happiercows.WebTestCase;

@ExtendWith(SpringExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("integration")
@DirtiesContext(classMode = ClassMode.BEFORE_EACH_TEST_METHOD)
public class DashboardWebIT extends WebTestCase {
    @Test
    public void newGameDashboardSectionsAndChatDefaultToHiddenFromStudents() throws Exception {
        setupUser(true);

        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Admin")).click();
        page.getByText("Create Game").click();

        page.getByTestId("GameForm-name").fill("Web Test Game For Dashboard Defaults");
        page.getByTestId("GameForm-Submit-Button").click();

        // A successful create redirects to the home page, which remounts the navbar.
        // Wait for the redirect to finish before opening the Admin dropdown; otherwise
        // the dropdown can be opened on the create page and then closed by the
        // navigation, so the "List Games" link never becomes visible.
        assertThat(page.getByTestId("gameCard-name-1")).hasText("Web Test Game For Dashboard Defaults");

        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Admin")).click();
        page.getByRole(
                        AriaRole.LINK,
                        new Page.GetByRoleOptions()
                                .setName("List Games")
                                .setExact(true))
                .click();

        page.getByTestId("AdminGameCard-Dashboard-1").click();

        // Every dashboard section should default to hidden from students until
        // an instructor explicitly enables it.
        assertThat(page.locator("label[for='DashboardPage-OverviewSection-visible-switch']"))
                .hasText("Hidden from Students");
        assertThat(page.locator("label[for='DashboardPage-CowsPerFarmerSection-visible-switch']"))
                .hasText("Hidden from Students");
        assertThat(page.locator("label[for='DashboardPage-HistogramSection-visible-switch']"))
                .hasText("Hidden from Students");
        assertThat(page.locator("label[for='DashboardPage-TrendsSection-visible-switch']"))
                .hasText("Hidden from Students");
        assertThat(page.locator("label[for='DashboardPage-HealthSection-visible-switch']"))
                .hasText("Hidden from Students");
        assertThat(page.locator("label[for='DashboardPage-TotalCowsSection-visible-switch']"))
                .hasText("Hidden from Students");
        assertThat(page.locator("label[for='DashboardPage-CapacityOverTimeSection-visible-switch']"))
                .hasText("Hidden from Students");

        // The leaderboard has everyone's numbers, so it can't be shown to students.
        assertThat(page.getByTestId("DashboardPage-LeaderboardSection-admins-only"))
                .hasText("Only admins can see this");
        assertThat(page.getByTestId("DashboardPage-LeaderboardSection-visible-switch")).hasCount(0);
    }
}

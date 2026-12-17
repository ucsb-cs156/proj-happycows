package edu.ucsb.cs156.happiercows.web;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.BoundingBox;

import edu.ucsb.cs156.happiercows.WebTestCase;

/**
 * Checks where the parts of the play page are at different screen widths. The
 * frontend tests cannot check this, because they do not lay the page out.
 */
@ExtendWith(SpringExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("integration")
@DirtiesContext(classMode = ClassMode.BEFORE_EACH_TEST_METHOD)
public class PlayPageLayoutWebIT extends WebTestCase {

    private static final String[] SECTIONS_IN_ORDER = {
        "GamePlay", "GameOverview", "ManageCows", "FarmStats", "Profits", "HerdList"
    };

    @Test
    public void cards_stack_on_narrow_screens_and_are_side_by_side_on_wide_ones() throws Exception {
        setupUser(true);

        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Admin")).click();
        page.getByText("Create Game").click();
        page.getByTestId("GameForm-name").fill("Layout Test Game");
        assertThat(page.getByTestId("GameForm-capacityPerUser")).not().hasValue("");
        page.getByTestId("GameForm-Submit-Button").click();
        page.getByTestId("gameCard-button-Join-1").click();
        page.getByTestId("gameCard-button-Visit-1").click();
        checkLayoutAtEachWidth();

        // an admin's read-only view of the same farm
        page.navigate("http://localhost:8080/admin/play/1/user/1");
        assertThat(page.getByTestId("ManageCows-ViewOnly")).isVisible();
        checkLayoutAtEachWidth();
    }

    private void checkLayoutAtEachWidth() {
        for (String section : SECTIONS_IN_ORDER) {
            assertThat(page.getByTestId(section)).isVisible();
        }

        // a phone held upright, and one held sideways that is under 768 pixels wide
        for (int width : new int[] {360, 390, 667}) {
            setWidth(width);
            for (int i = 1; i < SECTIONS_IN_ORDER.length; i++) {
                assertBelow(SECTIONS_IN_ORDER[i], SECTIONS_IN_ORDER[i - 1]);
            }
            assertSameWidth("ManageCows", "GameOverview");
            assertSameWidth("FarmStats", "GameOverview");
            assertSameWidth("Profits", "GameOverview");
        }

        // a tablet
        setWidth(768);
        assertBelow("ManageCows", "GameOverview");
        assertNextTo("ManageCows", "FarmStats");
        assertBelow("Profits", "ManageCows");
        assertSameWidth("Profits", "GameOverview");
        assertBelow("HerdList", "Profits");

        // laptops
        for (int width : new int[] {992, 1200}) {
            setWidth(width);
            assertBelow("ManageCows", "GameOverview");
            assertNextTo("ManageCows", "FarmStats");
            assertNextTo("FarmStats", "Profits");
            assertBelow("HerdList", "ManageCows");
        }
    }

    private void setWidth(int width) {
        page.setViewportSize(width, 800);
        assertEquals(
                width,
                page.evaluate("document.documentElement.scrollWidth"),
                "the page should not scroll sideways at width " + width);
    }

    private BoundingBox box(String testid) {
        return page.getByTestId(testid).boundingBox();
    }

    private void assertBelow(String lower, String upper) {
        assertTrue(
                box(lower).y >= box(upper).y + box(upper).height,
                lower + " should be below " + upper);
    }

    private void assertNextTo(String left, String right) {
        assertEquals(box(left).y, box(right).y, 1, left + " and " + right + " should start level");
        assertEquals(box(left).height, box(right).height, 1, left + " and " + right + " should be the same height");
        assertTrue(
                box(right).x >= box(left).x + box(left).width - 1,
                right + " should be to the right of " + left);
    }

    private void assertSameWidth(String one, String other) {
        assertEquals(box(other).width, box(one).width, 1, one + " should be as wide as " + other);
    }
}

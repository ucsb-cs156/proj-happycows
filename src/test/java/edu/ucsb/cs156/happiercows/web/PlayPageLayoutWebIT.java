package edu.ucsb.cs156.happiercows.web;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.assertions.LocatorAssertions;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.BoundingBox;

import edu.ucsb.cs156.happiercows.WebTestCase;
import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.entities.Profit;
import edu.ucsb.cs156.happiercows.repositories.FarmerRepository;
import edu.ucsb.cs156.happiercows.repositories.ProfitRepository;

/**
 * Checks where the parts of the play page are at different screen widths. The
 * frontend tests cannot check this, because they do not lay the page out.
 */
@ExtendWith(SpringExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("integration")
@DirtiesContext(classMode = ClassMode.BEFORE_EACH_TEST_METHOD)
public class PlayPageLayoutWebIT extends WebTestCase {

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private ProfitRepository profitRepository;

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
        page.getByTestId("GameForm-showChat").click();
        page.getByTestId("GameForm-Submit-Button").click();
        page.getByTestId("gameCard-button-Join-1").click();
        page.getByTestId("gameCard-button-Visit-1").click();
        checkLayoutAtEachWidth();
        checkCowFaceAtEachWidth();
        checkChatAtEachWidth("playpage");

        // an admin's read-only view of the same farm
        page.navigate("http://localhost:8080/admin/play/1/user/1");
        assertThat(page.getByTestId("ManageCows-ViewOnly")).isVisible();
        checkLayoutAtEachWidth();
        checkCowFaceAtEachWidth();
        checkChatAtEachWidth("adminviewplaypage");

        checkProfitsTableAtEachWidth();
    }

    private void checkChatAtEachWidth(String testid) {
        Locator card = page.getByTestId(testid + "-chat-card");
        Locator button = page.getByTestId(testid + "-chat-toggle");
        String message = "Can we all agree to hold at 50 cows each for this week, " + testid + "?";

        // phones held upright and sideways, and a tablet: an open card, below everything else
        for (int width : new int[] {360, 390, 844, 991}) {
            setWidth(width);
            assertThat(card).isVisible();
            assertThat(button).not().isAttached();
            assertBelow(testid + "-chat-card", "HerdList");
            assertSameWidth(testid + "-chat-card", "GameOverview");
        }

        // a message can be sent from a small phone, and all of it can be seen
        setWidth(360);
        page.getByTestId("ChatMessageCreate-Message").fill(message);
        page.getByTestId("ChatMessageCreate-Send").click();
        for (int width : new int[] {360, 844}) {
            setWidth(width);
            for (Locator part : new Locator[] {
                page.getByText(message),
                page.getByTestId("ChatMessageCreate-Message"),
                page.getByTestId("ChatMessageCreate-Send")
            }) {
                part.scrollIntoViewIfNeeded();
                // not 1, because the browser scrolls by whole pixels: a part at a
                // fraction of a pixel can have less than a pixel of it cut off
                assertThat(part).isInViewport(new LocatorAssertions.IsInViewportOptions().setRatio(0.95));
            }
        }

        // on a phone held sideways, the whole card fits below the menu bar,
        // even with more messages than it has room for
        page.setViewportSize(844, 390);
        for (int i = 1; i <= 3; i++) {
            page.getByTestId("ChatMessageCreate-Message").fill(testid + " " + i);
            page.getByTestId("ChatMessageCreate-Send").click();
            assertThat(page.getByText(testid + " " + i)).isVisible();
        }
        card.evaluate("card => card.scrollIntoView({ block: 'end', behavior: 'instant' })");
        assertThat(card).isInViewport(new LocatorAssertions.IsInViewportOptions().setRatio(1));
        BoundingBox menuBar = page.locator(".navbar").boundingBox();
        assertTrue(
                card.boundingBox().y >= menuBar.y + menuBar.height,
                "the chat should not be behind the menu bar on a phone held sideways");

        // laptops: a button that opens and closes a window
        for (int width : new int[] {992, 1200}) {
            setWidth(width);
            assertThat(card).not().isAttached();
            assertThat(page.getByTestId("ChatPanel")).not().isAttached();
            button.click();
            assertThat(page.getByText(testid + " 3")).isInViewport();
            button.click();
            assertThat(page.getByTestId("ChatPanel")).not().isAttached();
        }
    }

    // The cow whose face shows the health of the farm is next to Cow Health
    // in Your Farm Stats, where nothing covers it (#457). The cow in the
    // background is often behind the cards.
    private void checkCowFaceAtEachWidth() {
        Locator cow = page.getByTestId("FarmStats-cowFace");
        // a new farm's cows are healthy
        assertThat(cow).hasAttribute("alt", "Smiling cow");
        // waits until the picture has loaded
        cow.evaluate("img => img.decode()");
        for (int width : new int[] {360, 768, 1200, 1440}) {
            setWidth(width);
            cow.evaluate("img => img.scrollIntoView({ block: 'center', behavior: 'instant' })");
            BoundingBox box = cow.boundingBox();
            assertEquals(48, box.width, 1, "the cow should not be squeezed at width " + width);
            assertEquals(48, box.height, 1, "the cow should not be squeezed at width " + width);
            // the middle and four points near the corners are all the cow,
            // not something in front of it
            assertEquals(
                    Boolean.TRUE,
                    cow.evaluate("""
                        img => {
                          const r = img.getBoundingClientRect();
                          return img.naturalWidth > 0
                            && [[0.5, 0.5], [0.2, 0.2], [0.8, 0.2], [0.2, 0.8], [0.8, 0.8]].every(
                              ([x, y]) => document.elementFromPoint(
                                r.left + x * r.width, r.top + y * r.height) === img);
                        }
                        """),
                    "the cow should be shown, with nothing in front of it, at width " + width);
        }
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

    private static final String TABLE_FITS = """
        wrapper => {
          const body = wrapper.closest('.card-body');
          const style = getComputedStyle(body);
          const right = body.getBoundingClientRect().right
            - parseFloat(style.paddingRight) - parseFloat(style.borderRightWidth);
          return [wrapper, ...wrapper.querySelectorAll('*')].every(part =>
            part.scrollWidth <= part.clientWidth
              && part.getBoundingClientRect().right <= right + 0.5);
        }
        """;

    // All four columns of the profits table fit in the card, without
    // scrolling sideways, even with a five-digit profit (#458). It used to
    // be too wide on a phone, and on a laptop from 992 to 1199 pixels.
    private void checkProfitsTableAtEachWidth() {
        Farmer farmer = farmerRepository.findByGameIdAndUserId(1L, 1L).orElseThrow();
        profitRepository.save(Profit.builder()
                .farmer(farmer)
                .amount(99999.99)
                .timestamp(LocalDateTime.of(2026, 12, 24, 4, 0))
                .numCows(1000)
                .avgCowHealth(100)
                .build());

        for (String url : new String[] {"/play/1", "/admin/play/1/user/1"}) {
            page.navigate("http://localhost:8080" + url);
            Locator table = page.getByTestId("PagedProfitsTable-CSS").locator("table");
            assertThat(table.getByText("$99999.99")).isVisible();
            for (int width : new int[] {360, 390, 768, 992, 1200}) {
                setWidth(width);
                // nothing in the table scrolls sideways, and every cell is
                // inside the card's padding, not on it or past it
                assertEquals(
                        Boolean.TRUE,
                        page.getByTestId("PagedProfitsTable-CSS").evaluate(TABLE_FITS),
                        "the profits table should fit in the card at width " + width + " on " + url);
            }
        }
    }
}

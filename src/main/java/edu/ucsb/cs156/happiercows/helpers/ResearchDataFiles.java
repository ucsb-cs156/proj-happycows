package edu.ucsb.cs156.happiercows.helpers;

import edu.ucsb.cs156.happiercows.entities.ConsentBriefing;
import edu.ucsb.cs156.happiercows.entities.Course;
import edu.ucsb.cs156.happiercows.entities.Farmer;
import edu.ucsb.cs156.happiercows.entities.FarmerActivity;
import edu.ucsb.cs156.happiercows.entities.Game;
import edu.ucsb.cs156.happiercows.entities.GameStats;
import edu.ucsb.cs156.happiercows.entities.Profit;
import edu.ucsb.cs156.happiercows.utilities.PacificTimeUtils;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;

/**
 * Writes the files of research data for a game, as the research data design
 * document describes (docs/design/research-data.md, issues #447 and #515).
 * Everything here is about players who agreed. Choosing them, and giving them
 * their identifiers, is up to the caller.
 */
public class ResearchDataFiles {

    private ResearchDataFiles() {}

    /**
     * A player who agreed, with everything that the files say about them.
     *
     * @param identifier their participant identifier: the game id, then their
     *     random three-digit number (see ParticipantNumberService)
     * @param briefing the briefing that they agreed to
     * @param activities their visits, purchases and sales, or null if the app
     *     does not record them for this game, because it is not linked to a
     *     course
     * @param chatMessages how many chat messages they wrote
     */
    public record Participant(
            long identifier,
            ConsentBriefing briefing,
            Farmer farmer,
            List<Profit> profits,
            List<FarmerActivity> activities,
            long chatMessages) {}

    /** The files in the .zip file, by name, in order */
    public static byte[] zip(Map<String, String> files) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            for (Map.Entry<String, String> file : files.entrySet()) {
                // This also ends the file before it.
                zip.putNextEntry(new ZipEntry(file.getKey()));
                zip.write(file.getValue().getBytes(StandardCharsets.UTF_8));
            }
        }
        return bytes.toByteArray();
    }

    /** One row, with the settings of the game */
    public static String gameCsv(Game game, Course course) throws IOException {
        StringBuilder out = new StringBuilder();
        CSVPrinter csv = new CSVPrinter(out, CSVFormat.DEFAULT);
        csv.printRecord(
                "game", "course", "term", "first_day", "last_day",
                "cow_price", "purchase_fee", "selling_fee", "milk_price", "starting_balance",
                "capacity_per_player", "carrying_capacity", "degradation_rate",
                "below_capacity_rule", "above_capacity_rule", "dashboard_shown", "chat_shown");
        csv.printRecord(
                game.getName(),
                course == null ? null : course.getCode(),
                course == null ? null : course.getTerm(),
                game.getStartingDate().toLocalDate(),
                game.getLastDate().toLocalDate(),
                money(game.getCowPrice()),
                money(game.getPurchaseFee()),
                money(game.getSellingFee()),
                money(game.getMilkPrice()),
                money(game.getStartingBalance()),
                game.getCapacityPerUser(),
                game.getCarryingCapacity(),
                BigDecimal.valueOf(game.getDegradationRate()).stripTrailingZeros().toPlainString(),
                game.getBelowCapacityHealthUpdateStrategy().name(),
                game.getAboveCapacityHealthUpdateStrategy().name(),
                yesOrNo(game.isShowLeaderboard()),
                yesOrNo(game.isShowChat()));
        return out.toString();
    }

    /**
     * A player in the list of names and participant identifiers (#515), which
     * only admins get
     *
     * @param studentId their perm number on the roster of the course, or null
     */
    public record NamedParticipant(long identifier, String name, String email, String studentId) {}

    /** One row for each participant, in the order of their identifiers */
    public static String participantsCsv(List<Participant> participants) throws IOException {
        StringBuilder out = new StringBuilder();
        CSVPrinter csv = new CSVPrinter(out, CSVFormat.DEFAULT);
        csv.printRecord(
                "participant", "briefing", "final_wealth", "final_cows", "final_health",
                "cows_bought", "cows_sold", "cow_deaths", "days_visited", "chat_messages");
        for (Participant participant : participants) {
            Farmer farmer = participant.farmer();
            csv.printRecord(
                    participant.identifier(),
                    participant.briefing().getContent().getTitle(),
                    money(farmer.getTotalWealth()),
                    farmer.getNumOfCows(),
                    farmer.getNumOfCows() == 0 ? null : money(farmer.getCowHealth()),
                    farmer.getCowsBought(),
                    farmer.getCowsSold(),
                    farmer.getCowDeaths(),
                    participant.activities() == null ? null : daysVisited(participant.activities()),
                    participant.chatMessages());
        }
        return out.toString();
    }

    /**
     * The list of names and participant identifiers (#515), in the order of the
     * identifiers. With it, an admin can link the homework of the players who
     * agreed to their research data.
     */
    public static String namesCsv(List<NamedParticipant> participants) throws IOException {
        StringBuilder out = new StringBuilder();
        CSVPrinter csv = new CSVPrinter(out, CSVFormat.DEFAULT);
        csv.printRecord("participant", "name", "email", "student_id");
        for (NamedParticipant participant : participants) {
            csv.printRecord(participant.identifier(), participant.name(), participant.email(), participant.studentId());
        }
        return out.toString();
    }

    /**
     * One row for each participant and day of the game, in the order of the
     * participant identifiers and then the dates
     */
    public static String daysCsv(Game game, List<Participant> participants, List<GameStats> stats)
            throws IOException {
        Map<LocalDate, GameStats> lastStats = lastOfEachDay(
                stats, s -> s.getCreateDate().atZone(PacificTimeUtils.ZONE).toLocalDate(), GameStats::getCreateDate);
        List<LocalDate> days = game.getStartingDate().toLocalDate()
                .datesUntil(game.getLastDate().toLocalDate().plusDays(1))
                .toList();

        StringBuilder out = new StringBuilder();
        CSVPrinter csv = new CSVPrinter(out, CSVFormat.DEFAULT);
        csv.printRecord(
                "participant", "date", "cows", "health", "visits", "cows_bought", "cows_sold", "over_capacity");
        for (Participant participant : participants) {
            // Profit and activity times are Pacific time (see issue #318).
            Map<LocalDate, Profit> milkings = lastOfEachDay(
                    participant.profits(), profit -> profit.getTimestamp().toLocalDate(), Profit::getTimestamp);
            Map<LocalDate, List<FarmerActivity>> activities = participant.activities() == null
                    ? null
                    : participant.activities().stream()
                            .collect(Collectors.groupingBy(activity -> activity.getTimestamp().toLocalDate()));
            for (LocalDate day : days) {
                Profit milking = milkings.get(day);
                List<FarmerActivity> activity = activities == null ? null : activities.getOrDefault(day, List.of());
                GameStats dayStats = lastStats.get(day);
                csv.printRecord(
                        participant.identifier(),
                        day,
                        milking == null ? null : milking.getNumCows(),
                        milking == null || milking.getNumCows() == 0 ? null : money(milking.getAvgCowHealth()),
                        activity == null ? null : count(activity, FarmerActivity.ACTIVITY_TYPE_PLAY_PAGE_VIEW),
                        activity == null ? null : cows(activity, FarmerActivity.ACTIVITY_TYPE_BUY),
                        activity == null ? null : cows(activity, FarmerActivity.ACTIVITY_TYPE_SELL),
                        dayStats == null ? null : yesOrNo(dayStats.getNumCows() > dayStats.getEffectiveCapacity()));
            }
        }
        return out.toString();
    }

    /**
     * The README. If any participant agreed to a briefing in beta test mode,
     * its first line says that this is test data.
     */
    public static String readme(Game game, List<Participant> participants, LocalDate madeOn) {
        List<ConsentBriefing> briefings = participants.stream()
                .map(Participant::briefing)
                .sorted(Comparator.comparing(ConsentBriefing::getId))
                .distinct()
                .toList();
        StringBuilder out = new StringBuilder();
        if (briefings.stream().anyMatch(ConsentBriefing::isBetaTestMode)) {
            out.append("TEST DATA, NOT FOR RESEARCH. Players agreed to a consent briefing in beta test\n")
                    .append("mode, which is only for testing the software. Do not use this data for research.\n\n");
        }
        out.append("HappyCows research data\n")
                .append("Game: ").append(game.getName()).append('\n')
                .append("Made on ").append(madeOn).append(".\n");
        List<String> approvals = briefings.stream()
                .filter(briefing -> !briefing.isBetaTestMode())
                .map(ConsentBriefing::getProtocolReference)
                .distinct()
                .toList();
        if (!approvals.isEmpty()) {
            out.append("Approved by the UCSB Human Subjects Committee: ")
                    .append(String.join(", ", approvals)).append('\n');
        }
        out.append('\n').append(ABOUT).append('\n')
                .append("Briefings that the players agreed to:\n");
        for (ConsentBriefing briefing : briefings) {
            out.append("* \"").append(briefing.getContent().getTitle()).append('"')
                    .append(briefing.isBetaTestMode() ? ", in beta test mode\n" : "\n");
        }
        out.append('\n').append(COLUMNS);
        return out.toString();
    }

    private static final String ABOUT = """
            This file has data from the players who agreed to share it for research. Each
            has a participant number: the number of the game, followed by a random
            three-digit number. It is the same in every file for this game. Please do not
            try to find out who anyone is.

            If you get a newer file for this game, delete this one and use the newer one.
            """;

    private static final String COLUMNS = """
            Money and health are rounded to two decimal places. Dates are in Pacific time.
            An empty value means that it is not known.

            game.csv: the settings of the game when this file was made
              game                 name of the game
              course, term         code and term of the course, or empty
              first_day, last_day  starting date and last date
              cow_price            price of a cow at full health
              purchase_fee         fee for each cow bought
              selling_fee          fee for each cow sold
              milk_price           profit each day from a cow at full health
              starting_balance     money that each player starts with
              capacity_per_player  cows that the pasture supports for each player
              carrying_capacity    cows that the pasture supports at least
              degradation_rate     how fast health changes
              below_capacity_rule  how health changes when the pasture is not full
              above_capacity_rule  how health changes when it is too full
              dashboard_shown      whether players had a link to the dashboard
              chat_shown           whether players could use the chat

            participants.csv: one row for each participant
              participant          participant number: the number of the game,
                                   followed by a random number from 100 to 999
              briefing             title of the briefing that they agreed to
              final_wealth         money at the end
              final_cows           cows at the end
              final_health         average health of their cows at the end, or empty
                                   if they had none
              cows_bought          cows bought during the whole game
              cows_sold            cows sold during the whole game
              cow_deaths           cows that died
              days_visited         days on which they opened the play page, or empty
                                   if the game was not linked to a course
              chat_messages        chat messages that they wrote

            days.csv: one row for each participant and day of the game
              participant          the same participant number as in participants.csv
              date                 the date
              cows                 cows when they were milked, normally at 4:00, or
                                   empty if they were not milked that day
              health               average health of the cows then, or empty if
                                   there were none
              visits               how often they opened the play page
              cows_bought          cows bought that day
              cows_sold            cows sold that day
                                   (visits, cows_bought and cows_sold are empty if
                                   the game was not linked to a course)
              over_capacity        whether the pasture had more cows than it supports,
                                   at the end of the day, or empty if not recorded
            """;

    private static String money(double amount) {
        return BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private static String yesOrNo(boolean value) {
        return value ? "yes" : "no";
    }

    private static long daysVisited(List<FarmerActivity> activities) {
        return activities.stream()
                .filter(activity -> activity.getActivityType() == FarmerActivity.ACTIVITY_TYPE_PLAY_PAGE_VIEW)
                .map(activity -> activity.getTimestamp().toLocalDate())
                .distinct()
                .count();
    }

    private static long count(List<FarmerActivity> activities, int type) {
        return activities.stream().filter(activity -> activity.getActivityType() == type).count();
    }

    private static int cows(List<FarmerActivity> activities, int type) {
        return activities.stream()
                .filter(activity -> activity.getActivityType() == type)
                .mapToInt(FarmerActivity::getNumCows)
                .sum();
    }

    /** The last item of each day, if it was milked or recorded more than once */
    private static <T, C extends Comparable<? super C>> Map<LocalDate, T> lastOfEachDay(
            List<T> items, Function<T, LocalDate> day, Function<T, C> time) {
        Map<LocalDate, T> last = new HashMap<>();
        items.stream().sorted(Comparator.comparing(time)).forEach(item -> last.put(day.apply(item), item));
        return last;
    }
}

# Research Data Design Document

This document says what data researchers get from HappyCows, and how it is anonymized. It belongs to the [consent form design document](consent-form.md), and answers the questions in issue [#446](https://github.com/ucsb-cs156/proj-happycows/issues/446).

**Status: proposed.** The answers below are recommendations. Staff have to agree with them, and the UCSB Human Subjects Committee has to review them ([#448](https://github.com/ucsb-cs156/proj-happycows/issues/448)), before any data is used for research.

## Summary

There are two versions of the data. An admin downloads either one as a .zip file ([#447](https://github.com/ucsb-cs156/proj-happycows/issues/447)), for one game at a time.

| | Anonymized version | Version with names |
| --- | --- | --- |
| What it has | Each player's results as low, middle or high. Averages for each day. | Each player's name, email address, results, and numbers for each day. |
| Who may get it | Anyone, including the instructor, and it may be published | Only researchers named in the approved protocol who are not staff of that course |
| When | After grades are final | After grades are final |
| If a player later says no | It can't be taken back, because nobody can tell which row is theirs | The researchers delete that player's rows |

The most important finding is that **removing names and rounding numbers does not make this data anonymous**. Anyone who can log in to the app can get the names and exact numbers of all the players, and can match them to the data. So the anonymized version has no detailed numbers for single players. Researchers who need those must use the version with names, and follow its rules.

## Decisions

### 1. Which data is included, and in how much detail?

| Data | Anonymized | With names | Reason |
| --- | --- | --- | --- |
| Wealth, cows, health, and cows bought, sold and died (`Farmer`) | Wealth and cows bought, as low, middle or high | Yes | These are the results of the game. |
| Cows and health each day (`Profit`) | Average of all players | Yes, for each player | Shows how the game develops. The profit is left out, because it is cows × health × milk price. |
| Visits, purchases and sales (`FarmerActivity`) | Average for each day, and days visited as low, middle or high | Count for each player and day | The date is enough for research. The exact time shows when somebody was awake or in class. |
| Current herds (`Herd`) | No | No | Only the herds that a player has now are stored. Herds that were sold or died are deleted, so there is no history to study. |
| Instructor reports (`Report`, `ReportLine`) | No | No | They exist only for the moments when an admin ran a report. Staff already have copies with names, so they are the easiest data to match. |
| Deaths with their times (`CowDeath`) | No | No | The app never writes to this table. Only each player's total is known, in `Farmer`. |
| Totals for the whole game (`GameStats`) | Only whether the pasture was over capacity | Same | See decision 3. |
| Chat messages (`ChatMessage`) | No | Only the number of messages | See decision 2. |

These are never included in either version: student id numbers, Google account details, pictures, job logs (they have the full name of every player), and everything about consent decisions, including signatures.

Two more rules apply to both versions:

* **Only players who agreed** are included. This is their newest decision at the time of the download.
* **Only students** are included if the game is linked to a course. Instructors and TAs who play are few and easy to recognize, and they play for other reasons.

### 2. Is chat included?

**No.** The version with names has only the number of messages that each player wrote.

* Messages are free text. They can name other players, or say things about them, and those players may not have agreed.
* A computer can't find every name, nickname or hint. A person would have to read every message, including those of players who said no.
* Replies show that a message is missing, and so that its author did not agree.

If a study needs the messages, the committee must approve that separately, and the briefing must ask for it clearly.

### 3. Are totals for the whole game included?

**No.** They are calculated from every player, including those who said no. If you subtract the players in the file from the total, you learn about the others: how many there are, and how many cows they have.

One fact is included for each day: whether the pasture was **over capacity**, as yes or no. The study of a shared pasture needs this. It says little more than the average health does, because health normally falls on those days for every player.

Health is rounded to whole numbers for the same reason. With the Linear rule, an exact change in one player's health is enough to calculate the total number of cows in the game.

### 4. How is each player labeled?

* **Anonymized version: not at all.** There is no code or number, so there is no key to keep or lose. A player can't be followed from day to day, from one game to another, or from one download to another.
* **Version with names:** by name and email address, and a player can be recognized in every game. There is no separate code.

A code for each player was considered. It would let researchers follow one player through the game. But then anyone who has the dashboard could find out who that player is. See [the analysis](#how-someone-could-still-be-identified).

### 5. What does the version with names include, and who may receive it?

It has the name and email address, so that researchers can combine it with test results, and the numbers in [the list below](#version-with-names). It does not have the student id number, because the email address is enough.

It may be given only to researchers who:

* are named in the protocol that the committee approved,
* are **not** an instructor or staff member of that course,
* get it in storage that only they can open, and not by email,
* do not also have the anonymized version of the same game, because the two could be compared, and
* delete it on the date in the protocol.

They should get test results only for the players in the file. A class list with everyone's results would show who did not agree.

### 6. What happens to data that was already handed over?

When a player changes from yes to no, they are left out of every later download.

* **Version with names:** an admin tells each researcher who received it. They delete the player's rows and confirm it.
* **Anonymized version:** nothing can be done, because nobody can tell which row is theirs.
* Results that were already published or calculated do not change.

The briefing must say this before the player decides.

## The files

Both versions have the same four files: `README.txt`, `game.csv`, `players.csv` and `days.csv`. All names and numbers in the examples are made up.

### Anonymized version

It is made only if at least **20** players would be in it. With fewer, the groups of players would be too small to hide anyone.

Before it makes the files, the app leaves out a random tenth of the players who agreed, and at least two. So nobody can conclude that a player who is missing said no.

**`game.csv`** has one row.

| Column | Meaning | Example |
| --- | --- | --- |
| `first_weekday` | Weekday of day 1 | `Thursday` |
| `days` | Number of days in the game | `70` |
| `cow_price` | Price of a cow at full health | `100` |
| `purchase_fee` | Fee for each cow bought | `0` |
| `selling_fee` | Fee for each cow sold | `0` |
| `milk_price` | Profit each day from a cow at full health | `1` |
| `starting_balance` | Money that each player starts with | `10000` |
| `capacity_per_player` | Cows that the pasture supports for each player | `50` |
| `carrying_capacity` | Cows that the pasture supports at least | `100` |
| `degradation_rate` | How fast health changes | `0.001` |
| `below_capacity_rule` | How health changes when the pasture is not full | `Constant` |
| `above_capacity_rule` | How health changes when it is too full | `Linear` |
| `dashboard_shown` | Whether players had a link to the dashboard | `yes` |
| `chat_shown` | Whether players could use the chat | `no` |

These are the settings at the time of the download. The app does not record earlier ones.

**`players.csv`** has one row for each player. Each column is `low`, `middle` or `high`, with about a third of the players in each group.

| Column | Meaning | Example |
| --- | --- | --- |
| `final_wealth` | Money at the end | `high` |
| `cows_bought` | Cows bought during the whole game | `low` |
| `days_visited` | Days on which the player opened the play page | `middle` |

For example, the first rows could be:

```csv
final_wealth,cows_bought,days_visited
high,low,middle
high,low,middle
high,low,middle
high,low,middle
high,low,middle
low,high,
```

Every row is the same as at least four others. If it is not, `days_visited` is left empty in that row, then `cows_bought`, and then `final_wealth`. If that is still not enough, the row is left out. Rows are sorted, so their order says nothing. The limits between the groups are not given, because each limit is the exact number of one player.

**`days.csv`** has one row for each day. The averages include only the players in `players.csv`, and all numbers are rounded to whole numbers.

| Column | Meaning | Example |
| --- | --- | --- |
| `day` | Day of the game, from 1 | `5` |
| `average_cows` | Cows for each player when the cows were milked | `14` |
| `average_health` | Average health of their cows at that time | `100` |
| `percent_visited` | Percentage of players who opened the play page | `52` |
| `average_bought` | Cows bought that day, for each player | `3` |
| `average_sold` | Cows sold that day, for each player | `0` |
| `over_capacity` | Whether the pasture had more cows than it supports | `no` |

```csv
day,average_cows,average_health,percent_visited,average_bought,average_sold,over_capacity
5,14,100,52,3,0,no
6,17,100,44,2,0,no
```

**`README.txt`** explains the columns and rules above.

```text
HappyCows research data: anonymized version
Made on 2026-12-18. Approved by the UCSB Human Subjects Committee: <number>

This file has some of the players of one game who agreed to share their data.
A player who agreed may still have been left out, at random or because too few
others had the same results. Do not conclude anything from who or how many are
missing.

Please do not try to identify anyone.

Briefing that the players agreed to: "HappyCows research, version 2"

<the meaning of each file and column>
```

If the game had more than one briefing, the README lists them all, and does not say how many players agreed to each.

### Version with names

There is no minimum number of players.

**`game.csv`** has the columns of the anonymized version, except that `first_weekday` is replaced by these:

| Column | Meaning | Example |
| --- | --- | --- |
| `game` | Name of the game | `CHEM 123 Game 1` |
| `course` | Code of the course, or empty | `CHEM 123` |
| `term` | Term of the course, or empty | `F26` |
| `first_day` | Starting date | `2026-10-01` |

**`players.csv`** has one row for each player.

| Column | Meaning | Example |
| --- | --- | --- |
| `full_name` | Name in their Google account | `Chris Gaucho` |
| `email` | Email address that they log in with | `cgaucho@ucsb.edu` |
| `briefing` | Briefing that they agreed to | `HappyCows research, version 2` |
| `final_wealth` | Money at the end, in whole dollars | `6243` |
| `final_cows` | Cows at the end | `65` |
| `final_health` | Average health of their cows at the end, or empty if they have none | `88` |
| `cows_bought` | Cows bought during the whole game | `80` |
| `cows_sold` | Cows sold during the whole game | `10` |
| `cow_deaths` | Cows that died | `5` |
| `days_visited` | Days on which they opened the play page | `31` |
| `chat_messages` | Chat messages that they wrote | `12` |

```csv
full_name,email,briefing,final_wealth,final_cows,final_health,cows_bought,cows_sold,cow_deaths,days_visited,chat_messages
Chris Gaucho,cgaucho@ucsb.edu,"HappyCows research, version 2",6243,65,88,80,10,5,31,12
Lauren Del Playa,ldelplaya@ucsb.edu,"HappyCows research, version 2",8926,25,91,25,0,0,9,0
```

**`days.csv`** has one row for each player and day.

| Column | Meaning | Example |
| --- | --- | --- |
| `email` | The player, as in `players.csv` | `cgaucho@ucsb.edu` |
| `date` | The date, in Pacific time | `2026-10-05` |
| `cows` | Cows when they were milked, normally at 4:00 | `20` |
| `health` | Average health of the cows at that time, or empty if there were none | `100` |
| `visits` | How often they opened the play page | `2` |
| `cows_bought` | Cows bought that day | `10` |
| `cows_sold` | Cows sold that day | `0` |
| `over_capacity` | Whether the pasture had more cows than it supports | `no` |

```csv
email,date,cows,health,visits,cows_bought,cows_sold,over_capacity
cgaucho@ucsb.edu,2026-10-05,20,100,2,10,0,no
cgaucho@ucsb.edu,2026-10-06,30,100,0,0,0,no
ldelplaya@ucsb.edu,2026-10-05,0,,1,25,0,no
ldelplaya@ucsb.edu,2026-10-06,25,100,0,0,0,no
```

**`README.txt`** starts with a warning.

```text
HappyCows research data: VERSION WITH NAMES. CONFIDENTIAL.
Made on 2026-12-18 for <name of the researcher>.
Approved by the UCSB Human Subjects Committee: <number>

Only the researchers named in the protocol may have this file. Do not share it,
publish it, or give it to anyone who teaches this course. Do not combine it
with the anonymized version. Delete it by <date>. If an admin tells you that a
player has changed their decision, delete that player's rows and confirm it.

<the meaning of each file and column>
```

### In both versions

* Daily cows and health come from `Profit`, and visits, purchases and sales by day from `FarmerActivity`. Whether the pasture was over capacity comes from the last `GameStats` of the day. Everything else about a player comes from `Farmer`.
* "At the end" means when the file is made. These numbers no longer change by then, because the app hides a game after its last date, and nobody can buy or sell in a hidden game. An admin should not show the game again before the file is made.
* If the game is not linked to a course, the app does not record visits, and does not record purchases and sales by day. Those columns are then empty.
* If the cows were milked more than once in a day, the last time counts.
* If the briefing is in beta test mode, the file name and the first line of the README say that this is test data, and is not to be used for research ([#447](https://github.com/ucsb-cs156/proj-happycows/issues/447)).

## How someone could still be identified

### What other people already know

We have to assume that the reader knows which class it was. Articles usually say so.

* **Every player** can see the name and exact wealth, cows, health, purchases, sales and deaths of every other player. This is on the dashboard, if the game shows it. If it does not, `GET /api/farmer/game/all` still sends this to anyone who is logged in, even for a game that they are not in, or that has ended.
* **Instructors and admins** also have downloaded reports with names, and can see every visit with its time.

The federal student privacy law (FERPA) is a useful test here. It says that data without names may be shared only if a student can't be identified, "taking into account other reasonably available information" ([34 CFR 99.31(b)(1)](https://www.law.cornell.edu/cfr/text/34/99.31)). That includes data that would let "a reasonable person in the school community" identify the student ([34 CFR 99.3](https://www.law.cornell.edu/cfr/text/34/99.3)).

### Why rounding is not enough

We simulated classes with the rules and default settings of the game, in which 80% of the players agreed. (The script is in the pull request that added this document.) We then tried to match each player in a file without names to the dashboard on the last day. This table shows how many players matched **exactly one name**.

| What the file has for each player | 25 players | 50 | 100 | 300 |
| --- | --- | --- | --- | --- |
| Exact wealth, cows, purchases, sales and deaths | 97% | 96% | 96% | 96% |
| The same, with cows rounded to 10 and wealth to 1000 | 73% | 66% | 54% | 56% |
| Only cows and health on one day, rounded to 10 and 5 | 32% | 19% | 16% | 10% |
| **The proposed `players.csv`** | **no file** | **0%** | **0%** | **0%** |

The rules of the game are real in this simulation, but how often players visit and buy is made up. Real percentages will be different. The last row does not depend on that, because every row is the same as at least four others.

The price is detail. In the simulated classes of 300, 90% of the rows still had a value for `days_visited`. In classes of 100 it was 76%, and in classes of 50 it was 42%. In classes of 25 there were normally fewer than 20 players left, so there is no anonymized file at all.

### Risks, and what is done about them

| Risk | What is done | What is left |
| --- | --- | --- |
| A player's numbers are matched to the dashboard or a report. | Only low, middle and high, in groups of at least five. | Someone who knows a person's wealth and cows bought, and knows that this person is in the file, may learn roughly how often they visited. |
| A player is followed from day to day. | `days.csv` has only averages. | One player with far more cows than the others can be visible in an average. |
| A small class gives everyone away. | No file with fewer than 20 players. | Little. |
| Messages, dates or times are recognized. | No messages. Days are numbered, and times are left out. | Little. |
| The size of the file shows how many said no. | The app leaves out a random tenth of the players who agreed, and at least two. The README says that some are missing, but not how many. | If very few agreed, that can be seen. |
| The averages are compared with the totals for the whole game. | Averages are rounded, and players are missing at random. | A rough total for everyone who is not in the file, whatever the reason. |
| Two files of the same game are compared, and the difference is one player who changed their mind. | One anonymized file for each game, made after the last date. The app warns an admin who asks for another one. | Someone who gets both files can compare them. |
| The instructor works out who said no. | No file before grades are final. The steps above apply to instructors too. | If nearly everyone in the class gave the same answer, an instructor can guess. |

The version with names is not anonymous in any way. Only the rules in decision 5 protect it.

## What the briefing has to say

The example text in the [consent form design document](consent-form.md) does not match this yet. The final text ([#448](https://github.com/ucsb-cs156/proj-happycows/issues/448)) should say that:

* researchers who do not teach the course may get the player's **name and email address**, with their results. The example says that data is shared only with course staff and the people who maintain HappyCows.
* anonymized data may be given to others or published, and can't be taken back after that.
* chat messages are not used, only their number.
* the researchers may combine the data with test results, if that is planned.

There are also two questions for the committee, or for the UCSB registrar:

* Is data from the game part of a student's education records? It probably is, because the app calculates participation grades from it.
* If so, does the briefing meet the rules for sharing the version with names? The consent must be signed and dated, and must say which records are shared, why, and with whom ([34 CFR 99.30](https://www.law.cornell.edu/cfr/text/34/99.30)).

## What has to change in the app

**Before the download is built ([#447](https://github.com/ucsb-cs156/proj-happycows/issues/447)):**

* Record **who each file was given to**, and not only who downloaded it. Otherwise nobody can be told when a player changes their decision.
* Show admins which files a player who changed their decision is in.
* Refuse an anonymized file with fewer than 20 players, and warn if the game already has one.

**Before a study starts,** because the missing data can't be recovered later. These are needed only if the researchers want the data:

* Wealth over time. Only the current wealth is stored.
* When cows died. Only the total is stored.
* Changes to the settings of a game while it is being played.

**In any case:** `GET /api/farmer/game/all` should send the players' numbers only if the game shows its dashboard, and only to people in that game. The chat also uses it, but needs only the names.

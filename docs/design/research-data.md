# Research Data Design Document

This document says what data researchers get from HappyCows, and how far it is anonymized. It belongs to the [consent form design document](consent-form-design.md), and answers the questions in issue [#446](https://github.com/ucsb-cs156/proj-happycows/issues/446).

**This is a starting point.** It describes a way to share data that can support an application to the UCSB Human Subjects Committee. The research team will decide what it wants to study and which data it needs, and the committee will review that plan. The columns below, and the text of the briefing, may change then.

## Summary

* An admin downloads a .zip file for one game ([#447](https://github.com/ucsb-cs156/proj-happycows/issues/447)), after grades are final, and gives it to the researchers.
* It has data only from players who agreed.
* It has **no names or email addresses**. Each player has a **participant number**, such as `12345` in game 12: the number of the game, followed by three random digits. A player keeps their number in every file of the game.
* Only admins can also download the **list of names and participant numbers** ([#515](https://github.com/ucsb-cs156/proj-happycows/issues/515)). With it, they link the homework of the players who agreed to the file, outside the app, and replace the names with the numbers. Researchers and instructors never get the list.
* Admins and the instructor, who can see everyone's numbers in the app, can still match the file to names. Players and other people can't. See [How anonymous is it?](#how-anonymous-is-it)

## Decisions

### 1. Which data is included, and in how much detail?

| Data | Included? | Reason |
| --- | --- | --- |
| Wealth, cows, health, and cows bought, sold and died (`Farmer`) | Yes, as they are at the end | These are the results of the game. |
| Cows and health each day (`Profit`) | Yes, for each player and day | Shows how the game develops. The profit is left out, because it is cows × health × milk price. |
| Visits, purchases and sales (`FarmerActivity`) | Yes, as numbers for each player and day | The exact times are left out. They are not needed to count, and they show when somebody was awake or in class. |
| Current herds (`Herd`) | No | Herds that were sold or died are deleted, so there is no history to study. |
| Instructor reports (`Report`, `ReportLine`) | No | They exist only for the moments when somebody ran a report. |
| Deaths with their times | No | The app never records them. The table `cowdeath`, which was meant for them, was never written to, and was removed in [#536](https://github.com/ucsb-cs156/proj-happycows/issues/536). Only each player's total is known, in `Farmer`. |
| Totals for the whole game (`GameStats`) | Only whether the pasture was over capacity | See decision 3. |
| Chat messages (`ChatMessage`) | Only how many each player wrote | See decision 2. |

These are never in the file for researchers: names, email addresses, student id numbers, user ids, Google account details, pictures, job logs, and signatures.

If the game is linked to a course, only students on its roster are included. Instructors and TAs who play are not.

### 2. Is chat included?

**No**, only the number of messages that each player wrote. Messages are free text. They can name the player who wrote them, or other players, who may not have agreed. This would identify people even to somebody who can't log in to the app.

### 3. Are totals for the whole game included?

**No.** They are calculated from every player, including those who said no.

One fact is included for each day: whether the pasture was **over capacity**, as yes or no. A study of a shared pasture needs it, and it shows nothing about any single player.

### 4. How is each player labeled?

With a **participant number** ([#515](https://github.com/ucsb-cs156/proj-happycows/issues/515)): the number of the game, followed by a random number from 100 to 999. In game 12, a player might be `12345`.

1. The first time a player is in a file of a game, the app draws a random number from 100 to 999 that nobody in the game has had, and saves it.
2. The player keeps it in every later file of the game, and in the list of names. If they change to no, they are left out, and nobody else gets their number. If they change back to yes, they have the same number again.
3. The rows are in the order of the numbers.

So neither the number nor the order of the rows says who a player is. The numbers are random, so there are always gaps between them, and a gap doesn't show that somebody is missing. The number of the game comes first, so two participants never have the same number, even in different games. The same player has different numbers in two games.

A game can have at most 900 participants. If more players agree, the app refuses to make the file, and says why.

### 5. Is there a version with names?

**Not for researchers, and not for instructors.** Researchers who do not teach the course don't get names or email addresses. An instructor who got them would see who agreed, and the consent form design says that instructors never see that.

**Admins can download a list of names and participant numbers** ([#515](https://github.com/ucsb-cs156/proj-happycows/issues/515)). It has one row for each player in the file: their participant number, name, email address and, if the game is linked to a course, their student id from the roster. Researchers often need to combine the file with other data, such as homework, or a pre-test and a post-test. An admin does that outside the app: they separate the homework of the players who agreed, and replace the names with the participant numbers, before the researchers get it. The list itself is never given to researchers or to the instructor.

The list has the same players and numbers as a file made at the same time, and may be made under the same conditions. The app records it like a file: who made it, who it is for, and when.

### 6. What happens to data that was already handed over?

When a player changes from yes to no, they are left out of every later download. The admin makes a new file and sends it to the researchers who have an older one. They delete the older one and use the new one.

The same goes for a list of names: the admin makes a new one, deletes the old one, and leaves that player's homework out of what the researchers get from then on. The other players keep their participant numbers, so homework that was already linked to them still matches the new file.

Results that were already published do not change. The briefing should say so.

## The files

The .zip file has four files: `README.txt`, `game.csv`, `participants.csv` and `days.csv`. Everything in the examples is made up.

Money and health are rounded to two decimal places.

### `game.csv`

One row, with the settings of the game at the time of the download. The app does not record earlier settings.

| Column | Meaning | Example |
| --- | --- | --- |
| `game` | Name of the game | `CHEM 123 Game 1` |
| `course` | Code of the course, or empty | `CHEM 123` |
| `term` | Term of the course, or empty | `F26` |
| `first_day` | Starting date | `2026-10-01` |
| `last_day` | Last date | `2026-12-09` |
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

### `participants.csv`

One row for each participant, in the order of their participant numbers.

| Column | Meaning | Example |
| --- | --- | --- |
| `participant` | Participant number: the number of the game, followed by a random number from 100 to 999 | `12345` |
| `briefing` | Briefing that they agreed to | `HappyCows research, version 2` |
| `final_wealth` | Money at the end | `6243.5` |
| `final_cows` | Cows at the end | `65` |
| `final_health` | Average health of their cows at the end, or empty if they have none | `88.25` |
| `cows_bought` | Cows bought during the whole game | `80` |
| `cows_sold` | Cows sold during the whole game | `10` |
| `cow_deaths` | Cows that died | `5` |
| `days_visited` | Days on which they opened the play page | `31` |
| `chat_messages` | Chat messages that they wrote | `12` |

```csv
participant,briefing,final_wealth,final_cows,final_health,cows_bought,cows_sold,cow_deaths,days_visited,chat_messages
12345,"HappyCows research, version 2",6243.5,65,88.25,80,10,5,31,12
12871,"HappyCows research, version 2",8926.14,25,91.4,25,0,0,9,0
```

### `days.csv`

One row for each participant and day, in the order of the participant numbers and then the dates.

| Column | Meaning | Example |
| --- | --- | --- |
| `participant` | The same participant number as in `participants.csv` | `12345` |
| `date` | The date, in Pacific time | `2026-10-05` |
| `cows` | Cows when they were milked, normally at 4:00 | `20` |
| `health` | Average health of the cows at that time, or empty if there were none | `100` |
| `visits` | How often they opened the play page | `2` |
| `cows_bought` | Cows bought that day | `10` |
| `cows_sold` | Cows sold that day | `0` |
| `over_capacity` | Whether the pasture had more cows than it supports | `no` |

```csv
participant,date,cows,health,visits,cows_bought,cows_sold,over_capacity
12345,2026-10-05,20,100,2,10,0,no
12345,2026-10-06,30,100,0,0,0,no
12871,2026-10-05,0,,1,25,0,no
12871,2026-10-06,25,100,0,0,0,no
```

### `README.txt`

```text
HappyCows research data
Game: CHEM 123 Game 1
Made on 2026-12-18. Approved by the UCSB Human Subjects Committee: <number>

This file has data from the players who agreed to share it for research. Each
has a participant number: the number of the game, followed by a random
three-digit number. It is the same in every file for this game. Please do not
try to find out who anyone is.

If you get a newer file for this game, delete this one and use the newer one.

Briefings that the players agreed to: "HappyCows research, version 2"

<the meaning of each file and column>
```

### The list of names

Only for admins ([#515](https://github.com/ucsb-cs156/proj-happycows/issues/515)): a .csv file, such as `happycows-names-and-participant-numbers-game-12-2026-12-18.csv`, with one row for each participant in the order of their numbers.

| Column | Meaning | Example |
| --- | --- | --- |
| `participant` | The same participant number as in `participants.csv` | `12345` |
| `name` | Name of the player in the app | `Chris Gaucho` |
| `email` | Email address of the player | `cgaucho@ucsb.edu` |
| `student_id` | Student id (perm number) on the roster of the course, or empty if the game is not linked to a course | `1234567` |

```csv
participant,name,email,student_id
12345,Chris Gaucho,cgaucho@ucsb.edu,1234567
12871,Pat Storke,pstorke@ucsb.edu,7654321
```

### Where the numbers come from

* Daily cows and health come from `Profit`, and visits, purchases and sales by day from `FarmerActivity`. Whether the pasture was over capacity comes from the last `GameStats` of the day. Everything else about a player comes from `Farmer`.
* "At the end" means when the file is made. These numbers no longer change by then, because the app hides a game after its last date, and nobody can buy or sell in a hidden game. An admin should not show the game again before the file is made.
* If the game is not linked to a course, the app does not record visits, and does not record purchases and sales by day. Those columns are then empty.
* If the cows were milked more than once in a day, the last time counts.
* If the briefing is in beta test mode, the file name and the first line of the README say that this is test data, and is not to be used for research ([#447](https://github.com/ucsb-cs156/proj-happycows/issues/447)).
* A game may be tried out with a test briefing first, and get an approved one later. **From then on, a yes to a test briefing doesn't count** ([#514](https://github.com/ucsb-cs156/proj-happycows/issues/514)), so the file has only players who agreed to an approved briefing, and is not test data. A no always counts, whichever briefing it is about. The Research Data page says how many players are left out because of this. Their answers stay in the database, as a record of what they were asked.

The app does not store a player's wealth over time, when cows died, or earlier settings of a game. If a study needs one of these, the app has to store it before the study starts.

## How anonymous is it?

**For most people, it is anonymous.** Nothing in the file itself leads to a name. This includes the other players, because a player can see only their own numbers in the app ([#467](https://github.com/ucsb-cs156/proj-happycows/issues/467)). A player can find their own row, and nobody else's.

**For people who can see everyone's numbers in the app, it is not.** The file has exact numbers, and the app shows them the same numbers next to names. One exact wealth is normally enough to find a player. We accept this, because these people already know how the players did:

| Who | What they see in the app, with names | What the file would add |
| --- | --- | --- |
| Admins | Everything in the file, who agreed, and the list of names | Nothing |
| The instructor who owns the game, after [#438](https://github.com/ucsb-cs156/proj-happycows/issues/438) and [#439](https://github.com/ucsb-cs156/proj-happycows/issues/439) | Results, and what each player did each day | Who agreed |

So the one thing to protect is **who agreed**, and only from the instructor and the course staff. Two rules do that:

* **The file is not made before grades are final** ([#447](https://github.com/ucsb-cs156/proj-happycows/issues/447)). The example briefing promises this.
* **It is given only to researchers who are not staff of that course.** If the research team wants to give it to the instructor, or publish it, the plan for the committee and the briefing should say so.

## Questions for the committee

Issue [#448](https://github.com/ucsb-cs156/proj-happycows/issues/448) has a list of questions. This document adds two:

* Is the file anonymous enough under the federal student privacy law (FERPA)? Data without names may be shared if a student can't be identified, "taking into account other reasonably available information" ([34 CFR 99.31(b)(1)](https://www.law.cornell.edu/cfr/text/34/99.31)).
* May the file be published, or given to other researchers?

## What this means for the download

Issue [#447](https://github.com/ucsb-cs156/proj-happycows/issues/447) was written with two versions in mind, one of them with names. With the decisions above:

* There is one version of the file for researchers. Admins can also make the list of names ([#515](https://github.com/ucsb-cs156/proj-happycows/issues/515)).
* The app also records **who each file is for**, and not only who downloaded it. Otherwise nobody knows who needs a new file when a player changes their decision.
* For each game, the app shows admins which files were made before a player changed from yes to no, so that they can be replaced.
* Tests check that participant numbers are drawn at random from 100 to 999, that a number is never given twice in a game, that players keep their numbers in later files, and that the list of names has the same players and numbers as the file.

### How the app does it

* An admin makes the file on the game's Research Data page, which they open with a button on **Admin → List Games**. The same
  page lists the earlier files, and shows which ones need replacing.
* Only admins can make a file (`POST /api/admin/research-data/file`). The app refuses until the game's last date has passed, in
  Pacific time, and until the admin confirms that grades are final. The admin also says who the file is for.
* On the same page, the admin can choose to make the list of names instead (`POST /api/admin/research-data/names`), under the
  same conditions as the file. Only admins can make it.
* The app records who made each file or list of names, who it is for, and when (`research_data_files`, where `names_list` says
  which of the two it is). It does not record who was in the file.
* The participant numbers are in `participant_numbers`: one row for each player who has been in a file of a game, with their
  number and when they got it. Rows are only ever added. Like `research_data_files`, the table has no foreign key to the game,
  so the numbers stay if the game is deleted. Two admins who make files at the same moment don't draw the same number: the app
  locks the game while it gives out numbers, and the database refuses a number twice in a game.
* To show which files need replacing (`GET /api/admin/research-data/files`), the app works out who was in each file from the
  decisions that count: a player was in it if their newest decision was yes when it was made. Decisions are never changed or deleted, so
  this needs no list. It can count a player who agreed but was not in the file, such as one who had left the game. Then the
  admin replaces a file without need, which does no harm.
* If any player in the file agreed to a briefing in beta test mode, which is possible only if the game never had an approved one, the file name starts with `TEST-DATA-NOT-FOR-RESEARCH-`,
  and so does the first line of the README. The name of a list of names starts the same way.
* The file is made while the admin waits. For a class of a few hundred students, that takes a moment, so it is not a job.


# Consent Form Design Document

This document is about the design of the consent feature. The text of the form itself is in the
[sample consent form](sample-consent-form.md).

The goal of adding a consent form feature to Happycows is to provide for an informed consent process in cases
where the instructor wants to gather data from the game to use for research purposes.

Note that data from the game may be used for internal course improvement purposes without
obtaining informed consent; informed consent is required in the the specific circumstance
that the instructor wants to use the data to publish research results outside the institution.

In that case, they have an obligation under 45 CFR 46 (Subpart A) (the "Common Rule") to seek either
IRB approval or exemption, and in either case, to follow the principles of "Respect for Persons, Beneficence, and Justice",
which includes obtaining "informed consent" before using data from human subjects for research purposes.

# Note 

We will need to introduce an extra role called "Instructor" in between admin and player.

Instructor will have access to all the current features of admins, including creating games, creating courses, and manipulating
games.  However, they will only have control over games and course they themselves created, not those created by other instructors.

Furthermore, they will NOT have access to consent decisions while their course is in progress.   There will need to be a feature
where they only have access to this after the course is concluded, and maybe then, only data in some anonymized form.

# Features 

* As an admin or instructor, I can create and edit informed consent briefing documents.  These will have instructor scope (i.e. "belong" to an instructor)
* As an instructor, I can attach an informed consent briefing to Game so that each player, when joining the game, is provided the informed consent briefing
  before joining the game.
* While an informed consent briefing is attached to a game, it can not be modified. (See "Which game a briefing belongs to", below.)
  I can duplicate an existing briefing, to change it or to use the same text again. The duplicate of an approved briefing
  is approved too, because it has the same title and text. Any change to it takes the approval away.
* As a player, I can see the informed consent briefing, and either opt-in or opt-out of having my data used for research purposes.
  The version of the informed consent briefing, my decision, the date, and my full name (as an electronic signature) will be recorded.
* As a player, I can see (perhaps on the UserProfile page) the games where I have opted into an informed consent decision, and
  revoke that at any time.  If I declined to provide informed consent, I can also access the currently attached informed consent
  document, and opt in to that one.
* As an admin, I can download data from consenting students in a .zip file that I can make available to researchers.  Researchers
  who do not teach the course do not get names or email addresses; instead, each player has a random participant number.
  (See the [research data design document](research-data.md) for what data we provide, in what form, and the extent to
  which it is anonymized.)
* As an instructor, I cannot see individual consent decisions at any time; these are available only to admins.

# Which game a briefing belongs to

These rules are part of the epic [#507](https://github.com/ucsb-cs156/proj-happycows/issues/507). The first four came with
[#503](https://github.com/ucsb-cs156/proj-happycows/issues/503).

Two words matter here. A briefing is **attached** to a game if it belongs to it. The **active** briefing of a game is the
one that players are asked about now.

1. **One game.** A briefing is attached to no game, or to exactly one. To use the same text in a second game, duplicate it.
2. **Several in succession.** When a game gets another briefing, the one before it stays attached, but is no longer active.
   Players are then asked about the new one, even if they answered the earlier one.
3. **Detaching.** A briefing can be detached until a player has decided about it. Then it can be edited, deleted or
   attached to a game again. After the first decision it stays with its game, as a record of what the player was asked.
   If the active briefing is detached, the one before it is active again, and players who answered that one are not asked again.
4. **Stop asking, and ask again.** A game can stop asking at any time, for example if the committee pauses the study. Its
   briefings stay attached, but none is active, and players join and play without deciding. A player who said yes can still
   change it to no. **Ask again** makes the most recent briefing active again.

Deleting a game detaches the briefings that nobody has decided about. The others keep the number of the deleted game.

In the database, `consent_briefings.game_id` says which game a briefing is attached to, and `attached_at` since when.
`game.consent_briefing_id` is the active one, or null.

A player may decide at the moment when somebody detaches the briefing. Both lock the row of the game first, so one of them
waits for the other: either the briefing is detached and the player is told that it changed, or the decision is saved and the
briefing stays.

# Who owns a briefing

These rules came with [#504](https://github.com/ucsb-cs156/proj-happycows/issues/504) and
[#508](https://github.com/ucsb-cs156/proj-happycows/issues/508). They are like the ones for courses and games: a game in a
course has the owner of the course.

1. **Same owner.** A briefing in a game has the owner of the game. A game can only get a briefing of its owner, and a game
   with no owner can't get one. To use the text of somebody else's briefing, duplicate it: the copy belongs to whoever made
   it, and keeps the approval.
2. **It follows the game.** When an admin changes the owner of a game, on **List Games**, its briefings get the same owner,
   the ones that are no longer active too. When an admin changes the owner of a course, its games get that owner, and so do
   their briefings.
3. **A briefing in no game** can get another owner from an admin, on the list of briefings or on the page of the briefing.
   So can a briefing whose game was deleted. Admins see the owner of each briefing there; the owner of a briefing in a game
   has no **Change** button, but the name of the game.
4. **Choosing a briefing for a game.** An instructor sees only their own briefings. An admin sees all of them, so the form for
   a game offers an admin only the free briefings of the game's owner. A new game belongs to the admin who creates it,
   unless they choose another owner on **Create Game** ([#499](https://github.com/ucsb-cs156/proj-happycows/issues/499)).
   Then the form offers the briefings of the chosen owner, and takes off a briefing of the owner before.

Before these rules, a game could have a briefing of somebody else. The migration `032_give_briefings_the_owner_of_their_game`
gives each briefing in a game with an owner the owner of the game.

# Who can see what

Each game has a page with its briefings ([#506](https://github.com/ucsb-cs156/proj-happycows/issues/506)). To open it, go to
**List Games** and click **Consent Briefings** for the game. Briefings can also be detached there, and the game can stop
asking or ask again.

| | The player | The instructor of the game | Admins |
|---|---|---|---|
| The text of the game's briefings, and which one is active | the ones they were asked about | yes | yes |
| Who has decided about a briefing, and who in the game hasn't yet | no | yes | yes |
| What a player decided | only their own | **never** | only in the [research data](research-data.md), without names |

The page must not show anything that depends on what players decided, to anybody, because some of it would give a decision
away:

* It has no yes or no, and no count of either.
* It has each player once, without a date. A date, or the number of decisions, would show that somebody changed their mind.
* It has the player's name in the app, not the name that they typed as their signature.

The queries for this page (in `ConsentDecisionRepository`) select only names, so the decisions stay in the database. A test
checks that the answer of the server is the same after a player changes their decision.

# From a draft to an approved briefing

A briefing is in **beta test mode** until an admin approves it
([#512](https://github.com/ucsb-cs156/proj-happycows/issues/512)). Until then, players are told that it is only a test, and
their data can't be used for research.

1. An instructor or admin writes the briefing. The protocol number is not part of the text.
2. They download it, and submit it to the Human Subjects Committee.
3. Once the committee has approved exactly this text, or decided that it is exempt, an admin opens the page of the briefing,
   chooses **Approve**, and enters the protocol number or exemption reference. Players see it above the title.
4. The instructor chooses the briefing for a game.

Some rules keep the approval honest:

* **Changing the title or the text takes the approval away.** The page warns before it saves.
* **A test that is in a game can't be approved**, because its players were told that their data won't be used for research.
  If no player has decided yet, take it off the game, approve it, and choose it again. Otherwise, duplicate it, approve the
  copy, and choose the copy. Players are then asked again.
* **The reference can be corrected at any time**, also in a game, because that doesn't change what was approved.
* **An admin can take the approval away** while the briefing isn't in a game. A game can stop asking instead.

# Downloading a briefing

A briefing can be downloaded as a Word, PDF or Markdown file ([#511](https://github.com/ucsb-cs156/proj-happycows/issues/511)):

* **Instructors and admins** download it from the page of the briefing, to submit it to the Human Subjects Committee. The
  file has what players will read once the briefing is approved: the text, the question, both answers, the signature, and
  what the page says about changing the decision. It leaves out the notice about beta test mode, but a note at the top says
  whether the briefing is approved.
* **Players** download a copy to keep, on the page where they decide, and later on the page with their decision. If the
  briefing is only a test, their copy says so too. They can download only a briefing that their game asks about now, or that
  they have decided about.

The files are made on the server, from the parts of the briefing (`ConsentBriefingFileService`, and the `documents` package).
The words around those parts are in `src/main/resources/consent-form-words.json`. **They must be the same as on the page for
players**, `GameConsentBriefingPage`. If they aren't, a test fails, in the frontend and in the backend.

A PDF can only have characters that are in its fonts. The app comes with the free DejaVu fonts, which have the letters of
most European languages, and symbols such as ☰, but not Chinese, for example, or emojis. Those become a `#` in the PDF. The
Word and Markdown files don't have this problem.

# How decisions are stored

Each decision is a row in the `consent_decisions` table (issue [#443](https://github.com/ucsb-cs156/proj-happycows/issues/443)):
the player, the game, the exact briefing, yes or no, the date and time, and the full name that the player typed as an
electronic signature.

* Rows are only ever added. A player who changes their mind adds a new row, and the newest one for a game counts.
* A player can see only their own decisions (`GET /api/consent-decisions/mine`). No other endpoint returns them, and
  `User`, `Farmer` and `Game`, which are sent to the browser in many places, have no consent fields.
* Deleting a game, or removing a player from it, keeps its decisions. Anything that saves or copies a game, such as
  [#416](https://github.com/ucsb-cs156/proj-happycows/issues/416), must not give its decisions to an instructor.
* A player cannot join a game that has a briefing until they have decided about it, yes or no.

# Elements of informed consent

There are nine elements of informed consent listed in 45 CFR 46.116(b).   Not all will apply to HappyCows.
It is likely helpful to structure the form for the informed consent briefing in a way that ensures each of these is addressed.
HappyCows does this: a briefing has one field for each element.

The draft text of the form is in the [sample consent form](sample-consent-form.md). It is written as a consent form, following
UCSB's guidance on [writing a consent form](https://www.research.ucsb.edu/writing-consent-form) and its
[sample consent form](https://www.research.ucsb.edu/sites/default/files/forms/hs/sample%20consent%20form.docx).
The notes below say where the sample addresses each element.

Note that the sample has NOT yet been evaluated by the Human Subjects Committee at UCSB; it is simply a first draft to illustrate one possible way that the informed consent briefing might comply with 45 CFR 46.116(b).   It will be necessary to supply a specific briefing to the HSC for review to either obtain approval of a protocol, or an exempt determination before this may be used for research.

If this is "beta tested" without such an approval in place, it should be made clear that this form is only in "beta test mode" to test the features of the software, that it is NOT legally binding, and that it will NOT be used as a basis for actual research.

* 46.116(b)(1) "A statement that the study involves research, an explanation of the purposes of the research and the expected duration of the subject's participation, a description of the procedures to be followed, and identification of any procedures that are experimental."

  In the sample: **Purpose** and **What happens if you take part**. The data that it lists is the data described in the
  [research data design document](research-data.md). It mentions homework and exam results only in an instruction to the
  research team, because HappyCows cannot yet connect them to the game data (see decision 5 there).

* 46.116(b)(2): A description of any reasonably foreseeable risks or discomforts to the subject.

  In the sample: **Risks**, in the words that UCSB's sample consent form suggests when there are no risks.

* 46.116(b)(3): A description of any benefits to the subject or to others that may reasonably be expected from the research.

  If there are no direct benefits, the researchers may tell subjects what they hope to learn,
  how that knowledge will contribute to the field of study or how the knowledge might benefit others if such a case can be made.

  In the sample: **Benefits**. It says that there are no direct benefits, in the words of UCSB's sample consent form, and that
  the research may help to improve the game for future students.

* 46.116(b)(4): A disclosure of appropriate alternative procedures or courses of treatment,
  if any, that might be advantageous to the subject.

  This requirement is primarily relevant for biomedical research. However, it might be applicable to social and behavioral research if behavioral interventions, such as novel teaching or therapeutic methods, are proposed.

  For HappyCows, this is likely irrelevant and can be omitted. The sample leaves it out, and the briefing marks this field *Not applicable*.

* 46.116(b)(5): A statement describing the extent, if any, to which confidentiality of records identifying the subject will be maintained.

  The description must include a full disclosure of any state-mandated reporting requirements, such as suspicion of child abuse and/or neglect or harm to others. State requirements vary, so IRBs and researchers must be aware of state-specific information.

  In the sample: **Confidentiality**. It says who sees what, as decided in the [research data design document](research-data.md):
  researchers get no names, only random participant numbers, and only after grades are final; the instructor, the course staff
  and the HappyCows administrators (the small team that maintains the software, currently Prof. Phill Conrad of the Computer
  Science department) see the game with names, as they do now; and only the administrators see each player's decision.

  It also says that while it is our intent to keep the records confidential, we cannot ensure absolute confidentiality,
  since educational and research data is subject to subpoena (though we consider this to be an unlikely outcome).

* 46.116(b)(6) For research involving more than minimal risk, an explanation as to whether any medical treatments are available if injury occurs and, if so, what they consist of, what compensation will be provided, and where further information may be obtained.

  This is likely not relevant to HappyCows and can be omitted. The sample leaves it out, and the briefing marks this field *Not applicable*.

* 46.116(b)(7): An explanation of whom to contact for answers to pertinent questions about the research and research subjects' rights, and whom to contact in the event of a research-related injury to the subject.

  In some field research, there may not be any way for subjects to call or email anyone about their questions and concerns. Alternative means of communication must be established, such as a local contact on the research team.

  In the sample: **Contact information**. Questions about the research go to the researchers or the instructor. For questions
  about participants' rights, the sample uses the words of UCSB's sample consent form, with the Human Subjects Committee's
  phone number, email address and mailing address.

* 46.116(b)(8): A statement that participation is voluntary, refusal to participate will involve no penalty or loss of benefits to which the subject is otherwise entitled, and the subject may discontinue participation at any time without penalty or loss of benefits to which the subject is otherwise entitled.

  Most researchers in the social and behavioral sciences are not in a position to impose penalties. However, specific study-related assurances that there will be no negative consequences associated with choosing not to take part might be appropriate. For example, parents may need to be assured that if they choose not to participate in a school-based, school-approved study their children's grades or placement will not be affected.

  In the sample: **Your participation is voluntary**. While participation in the game may be required as a course activity,
  the instructor and the course staff never see the player's decision, so it *cannot and will not* affect their grade.
  The instructor can see whether a player has answered, so that they can remind them, but not what they answered
  ([#506](https://github.com/ucsb-cs156/proj-happycows/issues/506)).
  A player can change their decision at any time on their profile page, which they reach by clicking their email address
  in the upper right corner (on a phone or a small screen, it is in the menu, ☰).

* 46.116(b)(9): One of the following statements about any research that involves the collection of identifiable private information or identifiable biospecimens:

  - A statement that identifiers might be removed from the identifiable private information or identifiable biospecimens and that, after such removal, the information or biospecimens could be used for future research studies or distributed to another investigator for future research studies without additional informed consent from the subject or the legally authorized representative, if this might be a possibility; or

  - A statement that the subject's information or biospecimens collected as part of the research, even if identifiers are removed, will not be used or distributed for future research studies.

  In the sample: **Future use of your data**. It uses the first statement, because this kind of "open data sharing" is common
  in current research, and makes research more reliable and repeatable. It gives the second statement as an alternative,
  in case the committee does not allow the data to be shared (see "Questions for the committee" in the
  [research data design document](research-data.md)).

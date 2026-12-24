export function getConsentBriefingSections() {
  return [
    {
      key: "element1",
      label:
        "Research purpose, expected duration, procedures, and experimental procedures",
      guidance:
        "Explain that this involves research, its purpose and duration, what participants will do, and any experimental procedures.",
      example:
        "The HappyCows game is designed to help you learn some of the material in this course in a fun way. Your instructor is collaborating with [insert names here] to collect and publish data about whether the game is working as intended. If you give your consent, we will use data from how you play the game, along with your responses to some of the homework and exams in the course to study how students play the game, and how well the game works. We will anonymize your data before reporting anything in published articles.",
    },
    {
      key: "element2",
      label: "Reasonably foreseeable risks or discomforts",
      guidance:
        "Describe any risks or discomforts participants may reasonably experience.",
      example:
        "There are no known risks or discomfort associated with playing this game, or giving your consent to participate in the research.",
    },
    {
      key: "element3",
      label: "Expected benefits",
      guidance:
        "Describe benefits to participants or others; say when there are no direct benefits.",
      example:
        "There are no direct benefits to you for allowing us to use your data for research. However, your participation may help us to improve the game for future students, both at UCSB and beyond.",
    },
    {
      key: "element4",
      label: "Alternative procedures or courses of treatment",
      guidance:
        "Describe advantageous alternatives, if applicable. The design document notes this is likely irrelevant to HappyCows and can be omitted. No example was provided.",
    },
    {
      key: "element5",
      label: "Confidentiality of records",
      guidance:
        "Explain how identifying records will be protected, who can access them, and any limits to confidentiality.",
      example:
        "Note that we will make every effort to keep the data from this game confidential to the extent allowable; it will be shared only with course staff, with the small team that maintains the HappyCows software (Prof. Phill Conrad of the Computer Science department). We should note that while it is our intent to keep your records confidential, we cannot ensure absolute confidentiality since educational and research data is subject to subpoena (though we consider this to be an unlikely outcome.)",
    },
    {
      key: "element6",
      label:
        "Treatment, compensation, and further information for research-related injury",
      guidance:
        "For research involving more than minimal risk, explain available treatment, compensation, and where to get information. The design document notes this is likely not relevant to HappyCows and can be omitted. No example was provided.",
    },
    {
      key: "element7",
      label: "Research and participant-rights contacts",
      guidance:
        "Provide contacts for questions about the research, participant rights, and research-related injury.",
      example:
        "If you have any questions about your rights pertaining to this research, you are encouraged to ask your instructor. Or you may also contact the Office of Human Subjects via their website: https://www.research.ucsb.edu/human-subjects/about, via email at hsc@research.ucsb.edu, via telephone at 805-893-3807 or 805-893-4290, via fax at 805-893-2611, or via mail at: Human Subjects Coordinator, Office of Research, 3227 Cheadle Hall, University of California, Santa Barbara, Santa Barbara, CA 93106-2050.",
    },
    {
      key: "element8",
      label: "Voluntary participation and the right to withdraw",
      guidance:
        "Explain that participation is voluntary, refusal has no penalty, and participants may withdraw without penalty.",
      example:
        "While participation in the game may be required as a course activity, your informed consent decision (i.e. whether you say yes or no below) will not be made available to the instructor or course staff before course grades are assigned, and therefore cannot and will not impact your grade in this course. Your instructor can see whether you have answered this question, so that they can remind you to answer, but not what you answered. In addition, if you change your mind about participation, you may update your consent decision at any time by logging into the HappyCows website, and then clicking on your email address in the upper right hand corner (on a phone or a small screen, it is in the menu, ☰). There you will find a place where you can see your previous informed consent decisions and update them.",
    },
    {
      key: "element9",
      label: "Use or sharing of information in future research",
      guidance:
        "Explain whether identifiable information may be de-identified and used or shared for future research.",
      example:
        "Note that for consenting students, data that has had personally identifying information removed (i.e. anonymized data) may be made available to other researchers for analysis. This kind of 'open data sharing' is common in current research, and make research more reliable and repeatable.",
    },
  ];
}

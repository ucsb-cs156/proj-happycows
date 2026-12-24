// What GET /api/admin/owners returns. The courses and games are the ones in
// coursesFixtures.threeCourses and gamePlusFixtures.threeGamePlus. The third
// of each has no owner. Every briefing has one.
export const ownersFixtures = {
  owners: {
    people: [
      {
        id: 1,
        fullName: "Ada Admin",
        email: "ada@ucsb.edu",
        canOwn: true,
      },
      {
        id: 2,
        fullName: "Ines Instructor",
        email: "ines@ucsb.edu",
        canOwn: true,
      },
      {
        id: 3,
        fullName: "Finn Formerly",
        email: "finn@ucsb.edu",
        canOwn: false, // was an instructor, and still owns something
      },
    ],
    courses: { 1: 2, 2: 3 },
    games: { 1: 2, 2: 3 },
    briefings: { 7: 2, 8: 1 },
  },
};

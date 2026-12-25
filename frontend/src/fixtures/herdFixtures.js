const herdFixtures = {
  severalHerds: [
    { id: 11, userId: 1, gameId: 1, herdNumber: 1, numCows: 3, health: 100 },
    { id: 12, userId: 1, gameId: 1, herdNumber: 2, numCows: 7, health: 62.345 },
  ],
  // one herd for each face of the cow (see cowFaces.js)
  herdsAtEveryHealth: [
    { id: 21, userId: 1, gameId: 1, herdNumber: 1, numCows: 4, health: 91.5 },
    { id: 22, userId: 1, gameId: 1, herdNumber: 2, numCows: 6, health: 63 },
    { id: 23, userId: 1, gameId: 1, herdNumber: 3, numCows: 2, health: 37.25 },
    { id: 24, userId: 1, gameId: 1, herdNumber: 4, numCows: 5, health: 12 },
  ],
};
export default herdFixtures;

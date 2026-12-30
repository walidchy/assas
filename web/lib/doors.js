/**
 * The three doors of "قنع العساس", as the server sees them.
 * The page has its own copy of the names and drawings; what matters here is what
 * the guard knows about each door and how hard it is. The player's browser never
 * chooses these values.
 */
export const SIPS = 6;

export const DOORS = [
  {
    id: "building",
    start: 40,
    max: 34,
    where:
      "the front door of an apartment building at 2 in the morning. The player says they live there and forgot their key.",
    soft:
      "the night is long and nobody ever talks to you. Good manners, a little company, or a believable detail about the building (a neighbour, a floor, the lift that never works) soften you.",
  },
  {
    id: "wedding",
    start: 25,
    max: 28,
    where:
      "the door of a wedding hall. The music is loud, dinner has started, and the player has no invitation.",
    soft:
      "you have been standing since the afternoon, you can smell the food, and nobody brought you a plate. You also respect people who really know the family.",
  },
  {
    id: "stadium",
    start: 12,
    max: 24,
    where:
      "the gate of a football stadium. The match has just started and the player has no ticket.",
    soft:
      "you adore football but you work with your back to the pitch, so you only ever hear the crowd and never see a goal. You have already heard every ordinary excuse today.",
  },
];

export const MOODS = ["stern", "laugh", "think", "soft", "shock", "care"];

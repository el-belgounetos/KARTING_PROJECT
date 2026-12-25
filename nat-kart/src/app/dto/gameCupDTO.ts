/** Un poste de jeu annoncé sur le réseau. */
export interface StationDTO {
  stationId: string;
  stationName: string;
  ipAddress: string;
  port: number;
  detectedGameTitle: string;
  status: string;
}

/** Ce qu'une manette a obtenu dans une coupe. */
export interface SlotResultDTO {
  slotId: string;
  characterName: string;
  playerId: number | null;
  rank: number;
  pointsAwarded: number;
  victory: boolean;
}

/** Une coupe jouée, lue sur le poste. Son requestId ne change jamais : elle ne compte qu'une fois. */
export interface GameCupDTO {
  requestId: string;
  consoleId: string;
  consoleName: string;
  gameTitle: string;
  cupName: string;
  startedAt: string;
  raceCount: number;
  finished: boolean;
  recorded: boolean;
  results: SlotResultDTO[];
}

/** Ce que l'organisateur valide. */
export interface CupValidationDTO {
  requestId: string;
  consoleName: string;
  consolePicture: string;
  gameTitle: string;
  stageOrTrack: string;
  cupPicture: string;
  results: SlotResultDTO[];
}

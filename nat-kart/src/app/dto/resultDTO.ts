/** Un résultat à AJOUTER : les points sont ceux de ce résultat, jamais un total. */
export interface ResultRequestDTO {
  requestId: string;
  playerId: number;
  points: number;
  victory: boolean;
  consoleName: string;
  consolePicture: string;
  cupName: string;
  cupPicture: string;
}

export interface ResultResponseDTO {
  /** Vrai si ce même envoi avait déjà été compté : rien n'a été ajouté de nouveau. */
  alreadyRecorded: boolean;
}

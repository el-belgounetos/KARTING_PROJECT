import { ConsoleDTO } from '../../dto/consoleDTO';
import { CupsDTO } from '../../dto/cupsDTO';
import { CupValidationDTO, GameCupDTO } from '../../dto/gameCupDTO';

/** Ce que l'organisateur a choisi pour une coupe : console et coupe du tournoi, joueur de chaque manette. */
export interface CupEntry {
  cup: GameCupDTO;
  console: ConsoleDTO | null;
  tournamentCup: CupsDTO | null;
  /** Joueur par manette ; une manette sans joueur n'est pas comptée. */
  players: Record<string, number | null>;
}

const WORDS_THAT_NAME_NO_CUP = ['cup', 'coupe'];

function wordsOf(name: string): string[] {
  return name.toLowerCase().split(/[^\p{L}\p{N}]+/u).filter(word => word !== '');
}

function findConsole(cup: GameCupDTO, consoles: ConsoleDTO[]): ConsoleDTO | null {
  const names = [cup.consoleId, cup.consoleName].map(name => name.toLowerCase());
  return consoles.find(console => names.includes(console.name.toLowerCase())) ?? null;
}

/** « MUSHROOM CUP » du jeu et « snes mushroom cup » du tournoi sont la même coupe. Sans certitude : aucune. */
function findCup(cup: GameCupDTO, console: ConsoleDTO | null): CupsDTO | null {
  const words = wordsOf(cup.cupName).filter(word => !WORDS_THAT_NAME_NO_CUP.includes(word));
  if (words.length === 0) {
    return null;
  }
  const matches = (console?.cups ?? []).filter(candidate => {
    const candidateWords = wordsOf(candidate.name);
    return words.every(word => candidateWords.includes(word));
  });
  return matches.length === 1 ? matches[0] : null;
}

/** Les joueurs ne sont jamais devinés : le jeu connaît les manettes, pas les personnes. */
export function openEntry(cup: GameCupDTO, consoles: ConsoleDTO[]): CupEntry {
  const console = findConsole(cup, consoles);
  return { cup, console, tournamentCup: findCup(cup, console), players: {} };
}

/** Ce qui empêche de valider, dans les mots de l'organisateur ; null si tout est prêt. */
export function missingIn(entry: CupEntry): string | null {
  const chosen = entry.cup.results.map(slot => entry.players[slot.slotId]).filter(id => id != null);
  if (!entry.console || !entry.tournamentCup) {
    return 'Choisissez la console et la coupe du tournoi.';
  }
  if (chosen.length === 0) {
    return 'Choisissez au moins un joueur.';
  }
  if (new Set(chosen).size !== chosen.length) {
    return 'Le même joueur est choisi pour deux manettes.';
  }
  return null;
}

export function toValidation(entry: CupEntry): CupValidationDTO | null {
  if (missingIn(entry) !== null || !entry.console || !entry.tournamentCup) {
    return null;
  }
  return {
    requestId: entry.cup.requestId,
    consoleName: entry.console.name,
    consolePicture: entry.console.picture,
    gameTitle: entry.cup.gameTitle,
    stageOrTrack: entry.tournamentCup.name,
    cupPicture: entry.tournamentCup.picture,
    results: entry.cup.results
      .filter(slot => entry.players[slot.slotId] != null)
      .map(slot => ({ ...slot, playerId: entry.players[slot.slotId] }))
  };
}

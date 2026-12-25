import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { Confirmation, ConfirmationService, MessageService } from 'primeng/api';
import { ConsoleDTO } from '../../dto/consoleDTO';
import { GameCupDTO, StationDTO } from '../../dto/gameCupDTO';
import { NotificationService } from '../../services/notification.service';
import { missingIn, openEntry } from './cup-entry';
import { GameResultsComponent } from './game-results.component';

const STATION: StationDTO = {
  stationId: 'gmk-station-salle', stationName: 'Salle', ipAddress: '127.0.0.1', port: 8080,
  detectedGameTitle: 'SMK', status: 'APPROVED'
};
const SNES: ConsoleDTO = {
  name: 'Snes', picture: 'Snes.png', count: 1,
  cups: [{ name: 'snes mushroom cup', picture: 'm.png' }, { name: 'snes star cup', picture: 's.png' }]
};
const CUP: GameCupDTO = {
  requestId: 'jeu-1', consoleId: 'snes', consoleName: 'SNES', gameTitle: 'SMK', cupName: 'MUSHROOM CUP',
  startedAt: '2026-12-25T14:00:00', raceCount: 5, finished: true, recorded: false,
  results: [
    { slotId: 'J2', characterName: 'YOSHI', playerId: null, rank: 1, pointsAwarded: 36, victory: true },
    { slotId: 'J1', characterName: 'MARIO', playerId: null, rank: 3, pointsAwarded: 18, victory: false }
  ]
};
const BASE = '/api/admin/discovery/consoles';
const CUPS_URL = `${BASE}/gmk-station-salle/cups`;
const COMMIT_URL = `${BASE}/gmk-station-salle/commit-results`;

describe('GameResultsComponent', () => {
  let component: GameResultsComponent;
  let fixture: ComponentFixture<GameResultsComponent>;
  let server: HttpTestingController;
  let confirmation: ConfirmationService;

  async function start(station: StationDTO, cup: GameCupDTO) {
    await TestBed.configureTestingModule({
      imports: [GameResultsComponent],
      providers: [
        provideHttpClient(), provideHttpClientTesting(), provideNoopAnimations(), MessageService, ConfirmationService,
        {
          provide: NotificationService,
          useValue: jasmine.createSpyObj<NotificationService>('NotificationService', ['success', 'error', 'info', 'warn'])
        }
      ]
    }).compileComponents();
    server = TestBed.inject(HttpTestingController);
    confirmation = TestBed.inject(ConfirmationService);
    fixture = TestBed.createComponent(GameResultsComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
    server.expectOne('/api/ranks').flush([
      { playerId: 1, name: 'Alice', points: 0, rank: 1, victory: 0 },
      { playerId: 2, name: 'Bob', points: 0, rank: 1, victory: 0 }]);
    server.expectOne('/api/consoles').flush([SNES]);
    server.expectOne(BASE).flush([station]);
    component.open(station);
    if (station.status === 'APPROVED') {
      server.expectOne(CUPS_URL).flush([cup]);
      fixture.detectChanges();
    }
  }

  afterEach(() => server.verify());

  it("envoie la coupe avec le joueur choisi et laisse de côté la manette sans joueur", async () => {
    await start(STATION, CUP);
    component.choosePlayer(component.entries()[0], 'J2', 1);
    component.validate(component.entries()[0]);

    const request = server.expectOne(COMMIT_URL);
    expect(request.request.body).toEqual({
      requestId: 'jeu-1', consoleName: 'Snes', consolePicture: 'Snes.png', gameTitle: 'SMK',
      stageOrTrack: 'snes mushroom cup', cupPicture: 'm.png',
      results: [{ ...CUP.results[0], playerId: 1 }]
    });
    request.flush(STATION);
    server.expectOne(CUPS_URL).flush([{ ...CUP, recorded: true }]);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Enregistrée');
    expect(fixture.nativeElement.textContent).not.toContain('Enregistrer cette coupe');
  });

  it("garde les choix quand l'envoi échoue", async () => {
    await start(STATION, CUP);
    component.choosePlayer(component.entries()[0], 'J1', 2);
    component.validate(component.entries()[0]);
    server.expectOne(COMMIT_URL).flush({ message: 'refus' }, { status: 409, statusText: 'Conflict' });
    server.expectOne(CUPS_URL).flush([CUP]);

    expect(component.entries()[0].players).toEqual({ J1: 2 });
  });

  it("demande confirmation quand le jeu n'a pas annoncé la fin", async () => {
    await start(STATION, { ...CUP, finished: false });
    let asked: Confirmation | undefined;
    confirmation.requireConfirmation$.subscribe(question => asked = question ?? undefined);
    component.choosePlayer(component.entries()[0], 'J1', 2);
    component.validate(component.entries()[0]);

    server.expectNone(COMMIT_URL);
    expect(asked?.header).toContain('en cours');
  });

  it("ne lit un poste qu'après l'avoir accepté", async () => {
    await start({ ...STATION, status: 'DISCOVERED' }, CUP);

    server.expectNone(CUPS_URL);
    server.expectOne(`${BASE}/gmk-station-salle/approve`).flush(STATION);
    server.expectOne(BASE).flush([STATION]);
    server.expectOne(CUPS_URL).flush([]);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Aucune coupe');
  });

  it('dit ce qui manque et ne devine ni le joueur ni une coupe inconnue', async () => {
    await start(STATION, CUP);
    const entry = openEntry(CUP, [SNES]);
    expect(entry.tournamentCup?.name).toBe('snes mushroom cup');
    expect(missingIn(entry)).toContain('au moins un joueur');
    expect(missingIn({ ...entry, players: { J1: 1, J2: 1 } })).toContain('deux manettes');
    expect(missingIn({ ...entry, players: { J1: 1, J2: 2 } })).toBeNull();
    expect(openEntry({ ...CUP, cupName: 'SUPER CUP' }, [SNES]).tournamentCup).toBeNull();
    expect(missingIn(openEntry({ ...CUP, consoleId: 'gc', consoleName: 'GameCube' }, [SNES])))
      .toContain('la console et la coupe');
  });
});

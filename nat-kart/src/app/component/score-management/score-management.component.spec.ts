import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { MessageService } from 'primeng/api';
import { ConsoleDTO } from '../../dto/consoleDTO';
import { RankingDTO } from '../../dto/rankingDTO';
import { ResultRequestDTO } from '../../dto/resultDTO';
import { LoadingService } from '../../services/loading.service';
import { NotificationService } from '../../services/notification.service';
import { ScoreManagementComponent } from './score-management.component';

const ALICE: RankingDTO = { playerId: 1, name: 'Alice', points: 27, rank: 1, victory: 1 };
const CUP = { name: 'Mushroom', picture: 'mushroom.png' };
const SNES: ConsoleDTO = { name: 'SNES', picture: 'snes.png', count: 1, cups: [CUP] };
const RESULTS_URL = '/api/results';

describe('ScoreManagementComponent', () => {
  let component: ScoreManagementComponent;
  let fixture: ComponentFixture<ScoreManagementComponent>;
  let server: HttpTestingController;
  let notifications: jasmine.SpyObj<NotificationService>;

  beforeEach(async () => {
    notifications = jasmine.createSpyObj<NotificationService>('NotificationService',
      ['success', 'error', 'info', 'warn']);
    await TestBed.configureTestingModule({
      imports: [ScoreManagementComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideNoopAnimations(),
        MessageService,
        { provide: NotificationService, useValue: notifications }
      ]
    }).compileComponents();

    server = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ScoreManagementComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
    server.expectOne('/api/ranks').flush([ALICE]);
    server.expectOne('/api/consoles').flush([SNES]);
    server.expectOne('/api/history/player/1').flush([]);
    fillForm();
  });

  function fillForm() {
    component.selectedConsole.set(SNES);
    component.selectedCups.set(CUP);
    component.valueToAdd.set(15);
    component.victory.set(true);
  }

  function send(): ReturnType<HttpTestingController['expectOne']> {
    component.updatePlayer();
    return server.expectOne(RESULTS_URL);
  }

  it('envoie les points à ajouter et jamais le nouveau total', () => {
    const body: ResultRequestDTO = send().request.body;

    expect(body).toEqual({
      requestId: body.requestId,
      playerId: 1,
      points: 15,
      victory: true,
      consoleName: 'SNES',
      consolePicture: 'snes.png',
      cupName: 'Mushroom',
      cupPicture: 'mushroom.png'
    });
    expect(body.requestId).toMatch(/^[0-9a-f]{32}$/);
  });

  it('en cas d\'échec, le dit, garde la saisie et renvoie le même numéro d\'envoi', () => {
    const first = send();
    const requestId = first.request.body.requestId;
    first.error(new ProgressEvent('error'));

    expect(notifications.error).toHaveBeenCalled();
    expect(notifications.success).not.toHaveBeenCalled();
    expect(component.valueToAdd()).toBe(15);
    expect(component.selectedCups()).toBe(CUP);
    expect(TestBed.inject(LoadingService).loading()).toBeFalse();

    expect(send().request.body.requestId).toBe(requestId);
  });

  it('après une réussite, le résultat suivant a un autre numéro d\'envoi', () => {
    const first = send();
    const requestId = first.request.body.requestId;
    first.flush({ alreadyRecorded: false }, { status: 201, statusText: 'Created' });

    expect(notifications.success).toHaveBeenCalled();
    expect(component.valueToAdd()).toBe(0);

    fillForm();
    expect(send().request.body.requestId).not.toBe(requestId);
  });

  it('dit quand le résultat avait déjà été compté', () => {
    send().flush({ alreadyRecorded: true });

    expect(notifications.info).toHaveBeenCalled();
    expect(notifications.success).not.toHaveBeenCalled();
  });

  it('un départ de la page n\'interrompt pas l\'enregistrement', () => {
    const request = send();
    fixture.destroy();

    expect(request.cancelled).toBeFalse();
    request.flush({ alreadyRecorded: false });
    expect(TestBed.inject(LoadingService).loading()).toBeFalse();
  });

  it('un champ de points vide n\'est pas envoyé', () => {
    component.valueToAdd.set(null);
    component.updatePlayer();

    server.expectNone(RESULTS_URL);
    expect(component.isUpdateButtonDisabled()).toBeTrue();
  });

  it('une suppression refusée n\'est pas annoncée comme faite', () => {
    component.deleteHistory({ id: 7, player: ALICE, console: SNES, cups: CUP, points: 15, victory: true });
    server.expectOne('/api/history/7').flush({ message: 'refus' }, { status: 409, statusText: 'Conflict' });

    expect(notifications.error).toHaveBeenCalledWith('Ligne non supprimée', 'refus');
    expect(notifications.info).not.toHaveBeenCalled();
  });
});

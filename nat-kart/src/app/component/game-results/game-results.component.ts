import { ChangeDetectionStrategy, Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { finalize, forkJoin } from 'rxjs';
import { ConfirmationService } from 'primeng/api';
import { ButtonModule } from 'primeng/button';
import { SelectModule } from 'primeng/select';
import { ConsoleDTO } from '../../dto/consoleDTO';
import { CupsDTO } from '../../dto/cupsDTO';
import { GameCupDTO, StationDTO } from '../../dto/gameCupDTO';
import { RankingDTO } from '../../dto/rankingDTO';
import { ApiService } from '../../services/api.service';
import { ImageService } from '../../services/image.service';
import { LoadingService } from '../../services/loading.service';
import { NotificationService } from '../../services/notification.service';
import { CupEntry, missingIn, openEntry, toValidation } from './cup-entry';

const STATIONS = 'admin/discovery/consoles';
const APPROVED = 'APPROVED';
const MANUAL = 'MANUAL';

/** Reprend les coupes jouées sur les postes : l'organisateur dit qui tenait chaque manette, puis valide. */
@Component({
  selector: 'app-game-results',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, FormsModule, ButtonModule, SelectModule],
  templateUrl: './game-results.component.html'
})
export class GameResultsComponent implements OnInit {
  stations = signal<StationDTO[]>([]);
  station = signal<StationDTO | null>(null);
  entries = signal<CupEntry[]>([]);
  players = signal<RankingDTO[]>([]);
  consoles = signal<ConsoleDTO[]>([]);
  /** Vrai quand les coupes du poste choisi ont été lues : une liste vide veut alors dire « aucune coupe ». */
  loaded = signal(false);

  readonly missingIn = missingIn;
  readonly imageService = inject(ImageService);
  readonly loadingService = inject(LoadingService);
  private api = inject(ApiService);
  private notifications = inject(NotificationService);
  private confirmation = inject(ConfirmationService);
  private destroyRef = inject(DestroyRef);

  ngOnInit() {
    forkJoin([this.api.get<RankingDTO[]>('ranks'), this.api.get<ConsoleDTO[]>('consoles')])
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(([players, consoles]) => {
        this.players.set(players ?? []);
        this.consoles.set(consoles ?? []);
        this.loadStations();
      });
  }

  loadStations() {
    this.api.get<StationDTO[]>(STATIONS)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(stations => this.stations.set((stations ?? []).filter(station => station.status !== MANUAL)));
  }

  isConnected(station: StationDTO): boolean {
    return station.status === APPROVED;
  }

  /** Un poste n'est lu qu'une fois accepté : n'importe quel appareil du réseau peut s'annoncer. */
  open(station: StationDTO) {
    if (this.isConnected(station)) {
      this.loadCups(station);
      return;
    }
    this.change(station, 'approve', accepted => this.loadCups(accepted));
  }

  disconnect(station: StationDTO) {
    this.change(station, 'disconnect', () => {
      if (this.station()?.stationId === station.stationId) {
        this.station.set(null);
        this.entries.set([]);
      }
    });
  }

  private change(station: StationDTO, action: string, done: (changed: StationDTO) => void) {
    this.api.post<StationDTO>(this.address(station, action), {}).subscribe({
      next: changed => {
        this.loadStations();
        done(changed);
      },
      error: (error: unknown) => this.report('Poste non modifié', error, "Le poste n'a pas pu être modifié.")
    });
  }

  loadCups(station: StationDTO) {
    this.station.set(station);
    this.loaded.set(false);
    this.loadingService.show();
    this.api.get<GameCupDTO[]>(this.address(station, 'cups'))
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.loadingService.hide()))
      .subscribe(cups => {
        this.loaded.set(cups !== null);
        this.entries.set((cups ?? []).map(cup => this.entryFor(cup)));
      });
  }

  /** Recharger ne fait pas perdre les choix en cours. */
  private entryFor(cup: GameCupDTO): CupEntry {
    const known = this.entries().find(entry => entry.cup.requestId === cup.requestId);
    return known ? { ...known, cup } : openEntry(cup, this.consoles());
  }

  chooseConsole(entry: CupEntry, console: ConsoleDTO | null) {
    this.update(entry, { console, tournamentCup: null });
  }

  chooseCup(entry: CupEntry, tournamentCup: CupsDTO | null) {
    this.update(entry, { tournamentCup });
  }

  choosePlayer(entry: CupEntry, slotId: string, playerId: number | null) {
    this.update(entry, { players: { ...entry.players, [slotId]: playerId } });
  }

  private update(entry: CupEntry, change: Partial<CupEntry>) {
    this.entries.update(entries => entries.map(other =>
      other.cup.requestId === entry.cup.requestId ? { ...other, ...change } : other));
  }

  validate(entry: CupEntry) {
    if (entry.cup.finished) {
      this.send(entry);
      return;
    }
    this.confirmation.confirm({
      header: 'Coupe peut-être en cours',
      message: "Le jeu n'a pas annoncé la fin de cette coupe. Une coupe enregistrée ne peut plus être reprise : "
        + 'ses dernières courses ne seraient pas comptées. Enregistrer quand même ?',
      icon: 'pi pi-exclamation-triangle',
      acceptLabel: 'Enregistrer',
      rejectLabel: 'Attendre',
      accept: () => this.send(entry)
    });
  }

  private send(entry: CupEntry) {
    const station = this.station();
    const validation = toValidation(entry);
    if (!station || !validation) {
      return;
    }
    this.loadingService.show();
    // Pas de takeUntilDestroyed : changer de page ne doit pas interrompre un enregistrement
    this.api.post<StationDTO>(this.address(station, 'commit-results'), validation)
      .pipe(finalize(() => this.loadingService.hide()))
      .subscribe({
        next: () => {
          this.notifications.success('Coupe enregistrée', 'Points et historique ont été mis à jour.');
          this.loadCups(station);
        },
        error: (error: unknown) => {
          this.report('Coupe non enregistrée', error, "La coupe n'a pas pu être enregistrée. Vous pouvez recliquer.");
          this.loadCups(station);
        }
      });
  }

  private report(title: string, error: unknown, fallback: string) {
    this.notifications.error(title, this.api.errorMessage(error, fallback));
  }

  private address(station: StationDTO, action: string): string {
    return `${STATIONS}/${encodeURIComponent(station.stationId)}/${action}`;
  }
}

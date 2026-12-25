import { Component, OnInit, signal, computed, inject, ChangeDetectionStrategy, DestroyRef } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize } from 'rxjs';
import { CommonModule } from '@angular/common';
import { HttpErrorResponse, HttpStatusCode } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { RankingDTO } from '../../dto/rankingDTO';
import { ConsoleDTO } from '../../dto/consoleDTO';
import { CupsDTO } from '../../dto/cupsDTO';
import { HistoryDTO } from '../../dto/historyDTO';
import { ResultRequestDTO, ResultResponseDTO } from '../../dto/resultDTO';
import { InputNumberModule } from 'primeng/inputnumber';
import { ButtonModule } from 'primeng/button';
import { SelectModule } from 'primeng/select';
import { ToggleSwitchModule } from 'primeng/toggleswitch';
import { TableModule } from 'primeng/table';
import { BadgeModule } from 'primeng/badge';
import { ScrollPanelModule } from 'primeng/scrollpanel';
import { ApiService } from '../../services/api.service';
import { LoadingService } from '../../services/loading.service';
import { NotificationService } from '../../services/notification.service';
import { ImageService } from '../../services/image.service';

const REQUEST_ID_BYTES = 16;

/** crypto.randomUUID n'existe pas sur une page ouverte en http par son adresse IP. */
function newRequestId(): string {
  const bytes = crypto.getRandomValues(new Uint8Array(REQUEST_ID_BYTES));
  return Array.from(bytes, byte => byte.toString(16).padStart(2, '0')).join('');
}

@Component({
  selector: 'app-score-management',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [
    CommonModule, ButtonModule, SelectModule, InputNumberModule,
    ToggleSwitchModule, BadgeModule, TableModule, ScrollPanelModule, FormsModule
  ],
  templateUrl: './score-management.component.html',
  styleUrl: './score-management.component.scss'
})
export class ScoreManagementComponent implements OnInit {
  // Signals for reactive state
  ranks = signal<RankingDTO[]>([]);
  consoles = signal<ConsoleDTO[]>([]);
  history = signal<HistoryDTO[]>([]);

  selectedRank = signal<RankingDTO | null>(null);
  selectedConsole = signal<ConsoleDTO | null>(null);
  selectedCups = signal<CupsDTO | null>(null);
  valueToAdd = signal<number | null>(0);
  victory = signal<boolean>(false);
  isHistoryVisible = signal<boolean>(true);

  // Computed signals for button state
  isUpdateButtonDisabled = computed(() => {
    const consoleName = this.selectedConsole()?.name;
    const cup = this.selectedCups()?.name;

    // Un champ de points vidé vaut null : rien n'est envoyé à la place de l'organisateur
    return !this.selectedRank()?.playerId || this.valueToAdd() === null || !consoleName || !cup;
  });

  private apiService = inject(ApiService);
  public loadingService = inject(LoadingService);
  private notificationService = inject(NotificationService);
  public imageService = inject(ImageService);
  private destroyRef = inject(DestroyRef);

  /** Gardé tant que l'envoi n'a pas abouti : renvoyé avec le même numéro, il ne compte qu'une fois. */
  private requestId = newRequestId();

  ngOnInit() {
    this.loadRanks();
    this.loadConsoles();
  }

  private loadRanks() {
    this.apiService.get<RankingDTO[]>('ranks')
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(ranks => {
        if (ranks) {
          this.ranks.set(ranks);
          const currentRank = this.selectedRank();
          if (currentRank?.playerId) {
            this.selectKarter(currentRank.playerId);
          } else if (ranks.length > 0) {
            this.selectNewRank(ranks[0]);
          }
        }
      });
  }

  private loadConsoles() {
    this.apiService.get<ConsoleDTO[]>('consoles')
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(consoles => {
        if (consoles) {
          const availableConsoles = consoles.filter(c => c.count > 0);
          this.consoles.set(availableConsoles);
        }
      });
  }

  selectNewRank(selectedRank: RankingDTO) {
    if (selectedRank.playerId !== this.selectedRank()?.playerId) {
      this.requestId = newRequestId();
    }
    this.selectedRank.set(selectedRank);
    if (selectedRank.playerId) {
      this.loadHistoryForPlayer(selectedRank.playerId);
    }
  }

  /** L'API ajoute les points, la victoire et la ligne d'historique ensemble : le total n'est jamais envoyé. */
  updatePlayer() {
    const result = this.buildResult();
    if (!result) return;

    this.loadingService.show();

    // Pas de takeUntilDestroyed : changer de page ne doit pas interrompre un enregistrement
    this.apiService.post<ResultResponseDTO>('results', result)
      .pipe(finalize(() => this.loadingService.hide()))
      .subscribe({
        next: (response) => {
          if (response.alreadyRecorded) {
            this.notificationService.info('Déjà enregistré', "Ce résultat avait déjà été compté : rien n'a été ajouté.");
          } else {
            this.notificationService.success('Résultat enregistré', "Points et historique ont été mis à jour");
          }
          this.requestId = newRequestId();
          this.resetForm();
        },
        error: (error: unknown) => {
          // Le formulaire reste rempli : recliquer renvoie le même résultat, compté une seule fois
          this.notificationService.error(
            'Points non enregistrés',
            this.apiService.errorMessage(error, 'Le résultat n\'a pas pu être enregistré. Vous pouvez recliquer.')
          );
          if (error instanceof HttpErrorResponse && error.status === HttpStatusCode.Conflict) {
            // Un premier envoi avait abouti sans que la réponse arrive : montrer ce qui est enregistré
            this.requestId = newRequestId();
            this.loadRanks();
          }
        }
      });
  }

  private buildResult(): ResultRequestDTO | null {
    const playerId = this.selectedRank()?.playerId;
    const points = this.valueToAdd();
    const console = this.selectedConsole();
    const cup = this.selectedCups();
    if (!playerId || points === null || !console || !cup) {
      return null;
    }
    return {
      requestId: this.requestId,
      playerId,
      points,
      victory: this.victory(),
      consoleName: console.name,
      consolePicture: console.picture,
      cupName: cup.name,
      cupPicture: cup.picture
    };
  }

  private selectKarter(playerId: number) {
    const karter = this.ranks().find(rank => rank.playerId === playerId);
    if (karter && karter.playerId) {
      this.selectedRank.set(karter);
      this.loadHistoryForPlayer(karter.playerId);
    }
  }

  private loadHistoryForPlayer(playerId: number) {
    if (!playerId) {
      this.history.set([]);
      return;
    }
    this.apiService.get<HistoryDTO[]>(`history/player/${playerId}`)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (history) => {
          if (history) {
            this.history.set(history);
          } else {
            this.history.set([]);
          }
        },
        error: () => {
          this.history.set([]);
        }
      });
  }

  // Computed signals
  cups = computed(() => {
    const currentConsole = this.selectedConsole();
    const currentHistory = this.history();
    if (!currentConsole || !currentConsole.cups) return [];

    return currentConsole.cups.filter(cup =>
      !currentHistory.some(entry => entry.cups.name === cup.name)
    );
  });

  // ... (existing code)

  onConsoleChange(val: ConsoleDTO | null) {
    this.selectedConsole.set(val);
    this.selectedCups.set(null);
  }

  // Removed old onConsoleSelected and getAvailableCups as they are replaced by the computed signal logic

  private resetForm() {
    this.loadRanks();
    this.valueToAdd.set(0);
    this.victory.set(false);
    this.selectedCups.set(null);
    this.selectedConsole.set(null);
    const currentRank = this.selectedRank();
    if (currentRank && currentRank.playerId) {
      this.loadHistoryForPlayer(currentRank.playerId);
    }
  }

  deleteHistory(entry: HistoryDTO) {
    this.apiService.delete(`history/${entry.id}`).subscribe({
      next: () => {
        this.notificationService.info('Historique', 'Ligne supprimée, points retirés');
        this.resetForm();
      },
      error: (error: unknown) => this.notificationService.error(
        'Ligne non supprimée',
        this.apiService.errorMessage(error, "La ligne d'historique n'a pas pu être supprimée.")
      )
    });
  }

  toggleHistory() {
    this.isHistoryVisible.update(v => !v);
  }
}

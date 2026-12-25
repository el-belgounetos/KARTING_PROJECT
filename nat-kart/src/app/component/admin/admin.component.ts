import { Component, OnInit, inject, DestroyRef, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';

import { FormsModule } from '@angular/forms';
import { InputNumberModule } from 'primeng/inputnumber';
import { CheckboxModule } from 'primeng/checkbox';
import { ButtonModule } from 'primeng/button';
import { TabsModule } from 'primeng/tabs';
import { ToggleSwitchModule } from 'primeng/toggleswitch';
import { ApiService } from '../../services/api.service';
import { LoadingService } from '../../services/loading.service';
import { NotificationService } from '../../services/notification.service';
import { ConfirmationService } from 'primeng/api';
import { ImageService } from '../../services/image.service';
import { PlayerDTO } from '../../dto/playerDTO';
import { ConsoleDTO } from '../../dto/consoleDTO';

interface PlayerStats {
    totalPlayers: number;
    playersWithAvatar: number;
    playersWithoutAvatar: number;
}

interface TeamStats {
    totalTeams: number;
    teamsWithLogo: number;
    teamsWithoutLogo: number;
}

interface TournamentConfig {
    id?: number;
    allowPlayerImageReuse: boolean;
    allowTeamLogoReuse: boolean;
}

interface MirrorStatus {
    enabled: boolean;
    pushConfigured: boolean;
    remoteQrAvailable: boolean;
    publicUrl: string;
    lastSyncSuccess: boolean | null;
    lastSyncAt: string | null;
    lastError: string | null;
}

type QrDisplayMode = 'local' | 'remote' | 'both';

interface PlanningConsoleRow {
    consoleId: number;
    name: string;
    enabled: boolean;
    joueursParPartie: number;
}

interface PlanningScoreInfo {
    score: number;
    collisions: number;
    maxRencontres: number;
}

interface TournamentPlanningResponse {
    sessions: {
        sessionNumber: number;
        consoles: {
            consoleId: number;
            groupes: {
                groupeNumber: number;
                playerIds: number[];
            }[];
        }[];
    }[];
    scoreInfo?: PlanningScoreInfo;
}

const DEFAULT_PLAYERS_PER_GAME = 4;
const DEFAULT_PLANNING_RESTARTS = 3;
const DEFAULT_PLANNING_ITERATIONS = 5000;

@Component({
    selector: 'app-admin',
    standalone: true,
    imports: [
        FormsModule,
        InputNumberModule,
        CheckboxModule,
        ButtonModule,
        TabsModule,
        ToggleSwitchModule
    ],
    templateUrl: './admin.component.html',
    styleUrl: './admin.component.scss'
})
export class AdminComponent implements OnInit {
    // Player generation
    playerCount = signal<number>(5);
    assignImage = signal<boolean>(true);
    loading = signal<boolean>(false);
    stats = signal<PlayerStats | null>(null);

    // Team generation
    teamCount = signal<number>(5);
    assignLogo = signal<boolean>(true);
    teamStats = signal<TeamStats | null>(null);

    // Tournament configuration
    tournamentConfig = signal<TournamentConfig>({
        allowPlayerImageReuse: false,
        allowTeamLogoReuse: false
    });

    // Tab selection
    selectedTabIndex = signal<string | number | undefined>("0");

    // QR Code & optional remote mirror
    qrMode = signal<QrDisplayMode>('local');
    mirrorStatus = signal<MirrorStatus | null>(null);
    mirrorSyncing = signal<boolean>(false);

    // Tournament planning generator
    planningPlayers = signal<PlayerDTO[]>([]);
    planningConsoleRows = signal<PlanningConsoleRow[]>([]);
    planningRestarts = signal<number>(DEFAULT_PLANNING_RESTARTS);
    planningIterations = signal<number>(DEFAULT_PLANNING_ITERATIONS);
    planningLoading = signal<boolean>(false);
    generatedPlanning = signal<TournamentPlanningResponse | null>(null);

    private apiService = inject(ApiService);
    private loadingService = inject(LoadingService);
    private notificationService = inject(NotificationService);
    private confirmationService = inject(ConfirmationService);
    public imageService = inject(ImageService);
    private destroyRef = inject(DestroyRef);

    ngOnInit() {
        this.loadStats();
        this.loadTeamStats();
        this.loadTournamentConfig();
        this.loadMirrorStatus();
        this.loadPlanningInputs();
    }

    loadStats() {
        this.apiService.get<PlayerStats>('admin/stats')
            .pipe(takeUntilDestroyed(this.destroyRef))
            .subscribe({
                next: (data) => {
                    this.stats.set(data);
                },
                error: () => {
                    // Error handled by ApiService
                }
            });
    }

    generatePlayers() {
        this.loading.set(true);
        this.apiService.post(`admin/generate-players/${this.playerCount()}?assignImage=${this.assignImage()}`, {})
            .pipe(takeUntilDestroyed(this.destroyRef))
            .subscribe({
                next: () => {
                    this.notificationService.success(
                        'Succès',
                        `${this.playerCount()} joueurs ont été générés avec succès !`
                    );
                    this.loading.set(false);
                    this.loadStats();
                },
                error: () => {
                    this.notificationService.error(
                        'Erreur',
                        'Une erreur est survenue lors de la génération des joueurs.'
                    );
                    this.loading.set(false);
                }
            });
    }

    resetParticipants() {
        this.confirmationService.confirm({
            message: 'Êtes-vous sûr de vouloir supprimer TOUS les participants ? Cette action est irréversible.',
            header: 'Confirmation de réinitialisation',
            icon: 'pi pi-exclamation-triangle',
            acceptLabel: 'Confirmer',
            rejectLabel: 'Annuler',
            acceptButtonStyleClass: 'p-button-danger',
            accept: () => {
                this.loading.set(true);
                this.apiService.delete('admin/players')
                    .pipe(takeUntilDestroyed(this.destroyRef))
                    .subscribe({
                        next: () => {
                            this.notificationService.success(
                                'Succès',
                                'Tous les participants ont été supprimés'
                            );
                            this.loading.set(false);
                            this.loadStats();
                        },
                        error: (error: unknown) => {
                            this.loading.set(false);
                            this.notificationService.error(
                                'Erreur',
                                this.apiService.errorMessage(error, 'Erreur lors de la réinitialisation')
                            );
                        }
                    });
            }
        });
    }

    // Team methods
    loadTeamStats() {
        this.apiService.get<TeamStats>('admin/team-stats')
            .pipe(takeUntilDestroyed(this.destroyRef))
            .subscribe({
                next: (data) => {
                    this.teamStats.set(data);
                },
                error: () => {
                    // Error handled by ApiService
                }
            });
    }

    generateTeams() {
        this.loading.set(true);
        this.apiService.post(`admin/generate-teams/${this.teamCount()}?assignLogo=${this.assignLogo()}`, {})
            .pipe(takeUntilDestroyed(this.destroyRef))
            .subscribe({
                next: () => {
                    this.notificationService.success(
                        'Succès',
                        `${this.teamCount()} équipes ont été générées avec succès !`
                    );
                    this.loading.set(false);
                    this.loadTeamStats();
                },
                error: () => {
                    this.notificationService.error(
                        'Erreur',
                        'Une erreur est survenue lors de la génération des équipes.'
                    );
                    this.loading.set(false);
                }
            });
    }

    resetTeams() {
        this.confirmationService.confirm({
            message: 'Êtes-vous sûr de vouloir supprimer TOUTES les équipes ? Cette action est irréversible.',
            header: 'Confirmation de réinitialisation',
            icon: 'pi pi-exclamation-triangle',
            acceptLabel: 'Confirmer',
            rejectLabel: 'Annuler',
            acceptButtonStyleClass: 'p-button-danger',
            accept: () => {
                this.loading.set(true);
                this.apiService.delete('admin/teams')
                    .pipe(takeUntilDestroyed(this.destroyRef))
                    .subscribe({
                        next: () => {
                            this.notificationService.success(
                                'Succès',
                                'Toutes les équipes ont été supprimées'
                            );
                            this.loading.set(false);
                            this.loadTeamStats();
                        },
                        error: (error: unknown) => {
                            this.loading.set(false);
                            this.notificationService.error(
                                'Erreur',
                                this.apiService.errorMessage(error, 'Erreur lors de la réinitialisation')
                            );
                        }
                    });
            }
        });
    }

    // Tournament configuration methods
    loadTournamentConfig() {
        this.apiService.get<TournamentConfig>('admin/tournament-config')
            .pipe(takeUntilDestroyed(this.destroyRef))
            .subscribe({
                next: (data) => {
                    if (data) {
                        this.tournamentConfig.set(data);
                    }
                },
                error: () => {
                    // Error handled by ApiService
                }
            });
    }

    saveTournamentConfig() {
        this.loading.set(true);
        this.apiService.put('admin/tournament-config', this.tournamentConfig())
            .pipe(takeUntilDestroyed(this.destroyRef))
            .subscribe({
                next: () => {
                    this.notificationService.success(
                        'Succès',
                        'Configuration sauvegardée avec succès !'
                    );
                    this.loading.set(false);
                },
                error: () => {
                    this.notificationService.error(
                        'Erreur',
                        'Erreur lors de la sauvegarde de la configuration.'
                    );
                    this.loading.set(false);
                }
            });
    }

    updateTournamentConfigPartial(updates: Partial<TournamentConfig>) {
        this.tournamentConfig.update(current => ({ ...current, ...updates }));
    }

    loadMirrorStatus() {
        this.apiService.get<MirrorStatus>('admin/mirror/status')
            .pipe(takeUntilDestroyed(this.destroyRef))
            .subscribe({
                next: (status) => {
                    this.mirrorStatus.set(status);
                },
                error: () => {
                    // Error handled by ApiService
                }
            });
    }

    setQrMode(mode: QrDisplayMode) {
        this.qrMode.set(mode);
    }

    getQrCodeUrl(mode: 'local' | 'remote'): string {
        return `${this.apiService.getApiBaseUrl()}/admin/qrcode?mode=${mode}`;
    }

    syncMirrorNow() {
        this.mirrorSyncing.set(true);
        this.apiService.post<MirrorStatus>('admin/mirror/sync', {})
            .pipe(takeUntilDestroyed(this.destroyRef))
            .subscribe({
                next: (status) => {
                    this.mirrorStatus.set(status);
                    this.mirrorSyncing.set(false);
                    if (status?.lastSyncSuccess) {
                        this.notificationService.success('Miroir', 'Classement synchronisé à distance.');
                    } else {
                        this.notificationService.error('Miroir', status?.lastError || 'Échec de synchronisation.');
                    }
                },
                error: () => {
                    this.mirrorSyncing.set(false);
                }
            });
    }

    loadPlanningInputs() {
        this.apiService.get<PlayerDTO[]>('players')
            .pipe(takeUntilDestroyed(this.destroyRef))
            .subscribe(players => {
                if (players) {
                    this.planningPlayers.set(players);
                }
            });

        this.apiService.get<ConsoleDTO[]>('consoles')
            .pipe(takeUntilDestroyed(this.destroyRef))
            .subscribe(consoles => {
                if (consoles) {
                    this.planningConsoleRows.set(
                        consoles.map((c, index) => ({
                            consoleId: index + 1,
                            name: c.name,
                            enabled: true,
                            joueursParPartie: DEFAULT_PLAYERS_PER_GAME
                        }))
                    );
                }
            });
    }

    togglePlanningConsole(consoleId: number, enabled: boolean) {
        this.planningConsoleRows.update(rows =>
            rows.map(r => (r.consoleId === consoleId ? { ...r, enabled } : r))
        );
    }

    updatePlanningConsolePlayers(consoleId: number, joueursParPartie: number) {
        this.planningConsoleRows.update(rows =>
            rows.map(r => (r.consoleId === consoleId ? { ...r, joueursParPartie } : r))
        );
    }

    generatePlanning() {
        const playerIds = this.planningPlayers()
            .map(p => p.id)
            .filter((id): id is number => id !== undefined && id !== null);
        const consoles = this.planningConsoleRows()
            .filter(c => c.enabled)
            .map(c => ({ consoleId: c.consoleId, joueursParPartie: c.joueursParPartie }));

        if (playerIds.length === 0 || consoles.length === 0) {
            this.notificationService.error('Planning', 'Il faut au moins 1 joueur et 1 console sélectionnée.');
            return;
        }

        this.planningLoading.set(true);
        this.apiService.post<TournamentPlanningResponse>('admin/planning/generate', {
            playerIds,
            consoles,
            nbRelances: this.planningRestarts(),
            nbIterationsParRelance: this.planningIterations()
        })
            .pipe(takeUntilDestroyed(this.destroyRef))
            .subscribe({
                next: (planning) => {
                    this.generatedPlanning.set(planning);
                    this.planningLoading.set(false);
                    this.notificationService.success('Planning', 'Planning généré avec succès !');
                },
                error: (error: unknown) => {
                    this.planningLoading.set(false);
                    this.notificationService.error('Planning',
                        this.apiService.errorMessage(error, 'Erreur lors de la génération du planning.'));
                }
            });
    }

    getPlayerLabel(playerId: number): string {
        const found = this.planningPlayers().find(p => p.id === playerId);
        return found?.pseudo || `Joueur #${playerId}`;
    }

    getConsoleLabel(consoleId: number): string {
        const found = this.planningConsoleRows().find(c => c.consoleId === consoleId);
        return found?.name || `Console #${consoleId}`;
    }
}

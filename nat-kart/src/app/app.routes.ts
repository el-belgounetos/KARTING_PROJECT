import { Routes } from '@angular/router';
import { ChampionWheelComponent } from './component/champion-wheel/champion-wheel.component';
import { RankingComponent } from './component/ranking/ranking.component';
import { ScoreManagementComponent } from './component/score-management/score-management.component';
import { ConsoleWheelComponent } from './component/console-wheel/console-wheel.component';
import { ConsoleManagementComponent } from './component/console-management/console-management.component';
import { LoginComponent } from './component/login/login.component';
import { adminGuard } from './services/admin.guard';

export const routes: Routes = [
  { path: 'ranking', component: RankingComponent },
  { path: 'login', component: LoginComponent },
  { path: 'champion-wheel', component: ChampionWheelComponent, canActivate: [adminGuard] },
  { path: 'score-management', component: ScoreManagementComponent, canActivate: [adminGuard] },
  { path: 'game-results', canActivate: [adminGuard], loadComponent: () => import('./component/game-results/game-results.component').then(m => m.GameResultsComponent) },
  { path: 'console-wheel', component: ConsoleWheelComponent, canActivate: [adminGuard] },
  { path: 'console-management', component: ConsoleManagementComponent, canActivate: [adminGuard] },
  { path: 'players-teams', canActivate: [adminGuard], loadComponent: () => import('./component/players-teams-management/players-teams-management.component').then(m => m.PlayersTeamsManagementComponent) },
  { path: 'player-management', redirectTo: 'players-teams', pathMatch: 'full' }, // Old route redirect
  { path: 'team-management', redirectTo: 'players-teams', pathMatch: 'full' },  // Old route redirect
  { path: 'admin', canActivate: [adminGuard], loadComponent: () => import('./component/admin/admin.component').then(m => m.AdminComponent) },
  { path: '', redirectTo: 'ranking', pathMatch: 'full' },
  { path: '**', redirectTo: 'ranking' }
];

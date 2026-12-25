import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { ButtonModule } from 'primeng/button';
import { InputTextModule } from 'primeng/inputtext';
import { finalize } from 'rxjs';
import { ApiService } from '../../services/api.service';
import { AuthService } from '../../services/auth.service';

const DEFAULT_PAGE = '/score-management';

@Component({
  selector: 'app-login',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ReactiveFormsModule, ButtonModule, InputTextModule],
  template: `
    <main class="flex justify-center p-8">
      <form class="flex flex-col gap-4 w-full max-w-md bg-gray-700/90 p-8 rounded-2xl border border-white/10"
        [formGroup]="form" (ngSubmit)="login()">
        <h1 class="text-2xl font-bold text-white">Espace de l'organisateur</h1>
        <label for="admin-password" class="text-white">Mot de passe d'administration</label>
        <input pInputText id="admin-password" type="password" autocomplete="current-password"
          formControlName="password" [attr.aria-describedby]="error() ? 'login-error' : null" />
        @if (error()) {
        <p id="login-error" role="alert" class="text-red-300">{{ error() }}</p>
        }
        <p-button type="submit" label="Se connecter" icon="pi pi-lock-open" [loading]="loading()"
          [disabled]="form.invalid" />
      </form>
    </main>
  `
})
export class LoginComponent {
  form = new FormGroup({
    password: new FormControl('', { nonNullable: true, validators: Validators.required })
  });
  error = signal<string>('');
  loading = signal<boolean>(false);

  private auth = inject(AuthService);
  private apiService = inject(ApiService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  login() {
    if (this.form.invalid || this.loading()) {
      return;
    }
    this.error.set('');
    this.loading.set(true);
    this.auth.login(this.form.getRawValue().password)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: () => this.router.navigateByUrl(this.route.snapshot.queryParamMap.get('returnUrl') ?? DEFAULT_PAGE),
        error: (error: unknown) => this.error.set(this.apiService.errorMessage(error, 'Connexion impossible.'))
      });
  }
}

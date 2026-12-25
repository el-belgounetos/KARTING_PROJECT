import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

/**
 * Les pages de l'organisateur demandent d'abord le mot de passe.
 * Simple confort : c'est l'API qui refuse réellement les demandes sans mot de passe.
 */
export const adminGuard: CanActivateFn = (_route, state) =>
    inject(AuthService).loggedIn()
    || inject(Router).createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });

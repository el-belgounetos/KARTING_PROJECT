import { HttpErrorResponse, HttpInterceptorFn, HttpStatusCode } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { environment } from '../../environments/environment';
import { AuthService } from './auth.service';

const PUBLIC_PAGE = '/ranking';

/**
 * Joint le mot de passe d'administration aux demandes à notre API, jamais à une autre adresse (miroir).
 * S'il n'est plus accepté, il est oublié et la page de connexion s'ouvre.
 */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
    const auth = inject(AuthService);
    const router = inject(Router);
    const authorization = auth.authorization();

    if (!authorization
        || !request.url.startsWith(`${environment.apiUrl}/`)
        || request.headers.has('Authorization')) {
        return next(request);
    }

    return next(request.clone({ setHeaders: { Authorization: authorization } })).pipe(
        catchError((error: unknown) => {
            if (error instanceof HttpErrorResponse && error.status === HttpStatusCode.Unauthorized) {
                auth.logout();
                if (!router.url.startsWith(PUBLIC_PAGE)) {
                    router.navigate(['/login'], { queryParams: { returnUrl: router.url } });
                }
            }
            return throwError(() => error);
        })
    );
};

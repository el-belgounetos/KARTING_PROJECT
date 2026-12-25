import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, map, tap } from 'rxjs';
import { environment } from '../../environments/environment';

const STORAGE_KEY = 'nat-kart-admin';
const ADMIN_USERNAME = 'admin';

/**
 * Accès de l'organisateur : le mot de passe d'administration accompagne chaque demande à l'API.
 * Il est gardé jusqu'à la fermeture de l'onglet, pour survivre à un rechargement de la page.
 */
@Injectable({
    providedIn: 'root'
})
export class AuthService {
    private http = inject(HttpClient);
    private readonly storedAuthorization = signal<string | null>(sessionStorage.getItem(STORAGE_KEY));

    readonly authorization = this.storedAuthorization.asReadonly();
    readonly loggedIn = computed(() => this.storedAuthorization() !== null);

    /** Vérifie le mot de passe auprès de l'API avant de le garder. */
    login(password: string): Observable<void> {
        const authorization = `Basic ${toBase64(`${ADMIN_USERNAME}:${password}`)}`;
        return this.http.get(`${environment.apiUrl}/admin/stats`, {
            headers: new HttpHeaders({ Authorization: authorization })
        }).pipe(
            tap(() => {
                sessionStorage.setItem(STORAGE_KEY, authorization);
                this.storedAuthorization.set(authorization);
            }),
            map(() => undefined)
        );
    }

    logout(): void {
        sessionStorage.removeItem(STORAGE_KEY);
        this.storedAuthorization.set(null);
    }
}

/** btoa seul refuse les caractères hors latin1, un mot de passe peut en contenir. */
function toBase64(text: string): string {
    return btoa(String.fromCharCode(...new TextEncoder().encode(text)));
}

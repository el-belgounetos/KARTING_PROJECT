import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Observable, catchError, of } from 'rxjs';
import { NotificationService } from './notification.service';

import { environment } from '../../environments/environment';

@Injectable({
    providedIn: 'root'
})
export class ApiService {
    private baseUrl = environment.apiUrl;
    private http = inject(HttpClient);
    private notificationService = inject(NotificationService);

    private handleErrorOperator<T>() {
        return catchError<T, Observable<null>>((error) => {
            this.handleError(error);
            return of(null);
        });
    }

    getApiBaseUrl(): string {
        return this.baseUrl;
    }

    get<T>(endpoint: string): Observable<T | null> {
        return this.http.get<T>(`${this.baseUrl}/${endpoint}`)
            .pipe(this.handleErrorOperator<T>());
    }

    getExternal<T>(url: string): Observable<T | null> {
        return this.http.get<T>(url)
            .pipe(this.handleErrorOperator<T>());
    }

    post<T>(endpoint: string, body: unknown): Observable<T> {
        return this.http.post<T>(`${this.baseUrl}/${endpoint}`, body);
    }

    put<T>(endpoint: string, body: unknown): Observable<T> {
        return this.http.put<T>(`${this.baseUrl}/${endpoint}`, body);
    }

    /** Comme post et put, laisse passer l'erreur : l'appelant ne doit pas annoncer une suppression refusée. */
    delete<T>(endpoint: string): Observable<T> {
        return this.http.delete<T>(`${this.baseUrl}/${endpoint}`);
    }

    postFormData<T>(endpoint: string, formData: FormData): Observable<T> {
        return this.http.post<T>(`${this.baseUrl}/${endpoint}`, formData);
    }

    getBlob(endpoint: string): Observable<Blob | null> {
        return this.http.get(`${this.baseUrl}/${endpoint}`, { responseType: 'blob' })
            .pipe(this.handleErrorOperator<Blob>());
    }

    private handleError(error: HttpErrorResponse) {
        console.error('API Error:', error);

        this.notificationService.error(
            'Erreur',
            this.errorMessage(error, 'Une erreur est survenue lors de la communication avec le serveur.')
        );
    }

    /** Ce que l'API dit de l'erreur, sinon le texte de remplacement donné par l'appelant. */
    errorMessage(error: unknown, fallback: string): string {
        if (!(error instanceof HttpErrorResponse)) {
            return fallback;
        }
        if (error.status === 0) {
            return "Le serveur du tournoi ne répond pas. Vérifiez qu'il est lancé et que cet appareil est sur le même réseau.";
        }
        const fieldErrors: Record<string, string> | undefined = error.error?.errors;
        if (fieldErrors) {
            return Object.values(fieldErrors).join('\n');
        }
        return error.error?.message || error.error?.error || fallback;
    }
}

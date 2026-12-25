import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MessageService } from 'primeng/api';
import { ApiService } from './api.service';

describe('ApiService', () => {
  let api: ApiService;
  let server: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), MessageService]
    });
    api = TestBed.inject(ApiService);
    server = TestBed.inject(HttpTestingController);
  });

  it('appelle l\'API à l\'adresse de la page, pour les téléphones', () => {
    api.get('ranks').subscribe();
    const request = server.expectOne('/api/ranks');
    expect(request.request.method).toBe('GET');
    request.flush([]);
  });

  it('ne fait pas passer une suppression refusée pour une réussite', () => {
    let succeeded = false;
    let failed = false;
    api.delete('admin/players').subscribe({ next: () => succeeded = true, error: () => failed = true });
    server.expectOne('/api/admin/players').flush({}, { status: 500, statusText: 'Error' });

    expect(succeeded).toBeFalse();
    expect(failed).toBeTrue();
  });

  it('annonce une suppression réussie même si la réponse est vide', () => {
    let succeeded = false;
    api.delete('history/1').subscribe(() => succeeded = true);
    server.expectOne('/api/history/1').flush(null);

    expect(succeeded).toBeTrue();
  });

  it('reprend ce que dit l\'API', () => {
    const conflict = new HttpErrorResponse({ status: 409, error: { message: 'Pseudo déjà pris' } });
    const invalid = new HttpErrorResponse({ status: 400, error: { errors: { age: "L'âge est obligatoire" } } });
    const offline = new HttpErrorResponse({ status: 0 });

    expect(api.errorMessage(conflict, 'autre')).toBe('Pseudo déjà pris');
    expect(api.errorMessage(invalid, 'autre')).toBe("L'âge est obligatoire");
    expect(api.errorMessage(offline, 'autre')).toContain('ne répond pas');
    expect(api.errorMessage(new Error('x'), 'autre')).toBe('autre');
  });
});

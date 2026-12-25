import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';
import { adminGuard } from './admin.guard';
import { authInterceptor } from './auth.interceptor';
import { AuthService } from './auth.service';

const CHECK_URL = '/api/admin/stats';
const PASSWORD = 'mot de passe é€';
// echo -n 'admin:mot de passe é€' | base64
const AUTHORIZATION = 'Basic YWRtaW46bW90IGRlIHBhc3NlIMOp4oKs';

describe('Accès de l\'organisateur', () => {
  let auth: AuthService;
  let http: HttpClient;
  let server: HttpTestingController;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        provideRouter([])
      ]
    });
    auth = TestBed.inject(AuthService);
    http = TestBed.inject(HttpClient);
    server = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    server.verify();
    sessionStorage.clear();
  });

  function logIn() {
    auth.login(PASSWORD).subscribe();
    server.expectOne(CHECK_URL).flush({});
  }

  it('garde le mot de passe seulement si l\'API l\'accepte', () => {
    let refused = false;
    auth.login('faux').subscribe({ error: () => refused = true });
    server.expectOne(CHECK_URL).flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(refused).toBeTrue();
    expect(auth.loggedIn()).toBeFalse();

    logIn();
    expect(auth.loggedIn()).toBeTrue();
  });

  it('joint le mot de passe à notre API et jamais à une autre adresse', () => {
    logIn();

    http.delete('/api/history/1').subscribe();
    expect(server.expectOne('/api/history/1').request.headers.get('Authorization')).toBe(AUTHORIZATION);

    http.get('https://miroir.example/api/ranking.json').subscribe();
    const external = server.expectOne('https://miroir.example/api/ranking.json');
    expect(external.request.headers.has('Authorization')).toBeFalse();
  });

  it('oublie un mot de passe que l\'API ne veut plus et rend l\'erreur à l\'appelant', () => {
    logIn();
    spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    let failed = false;

    http.get('/api/players').subscribe({ error: () => failed = true });
    server.expectOne('/api/players').flush({}, { status: 401, statusText: 'Unauthorized' });

    expect(failed).toBeTrue();
    expect(auth.loggedIn()).toBeFalse();
  });

  it('renvoie un visiteur vers la connexion, puis laisse passer l\'organisateur', () => {
    const openPage = () => TestBed.runInInjectionContext(() =>
      adminGuard({} as ActivatedRouteSnapshot, { url: '/admin' } as RouterStateSnapshot));

    const redirect = openPage();
    expect(redirect instanceof UrlTree && redirect.toString()).toBe('/login?returnUrl=%2Fadmin');

    logIn();
    expect(openPage()).toBeTrue();
  });
});

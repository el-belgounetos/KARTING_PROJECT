import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { provideRouter } from '@angular/router';
import { MessageService } from 'primeng/api';
import { AppComponent } from './app.component';
import { AuthService } from './services/auth.service';

describe('AppComponent', () => {
  beforeEach(async () => {
    sessionStorage.clear();
    await TestBed.configureTestingModule({
      imports: [AppComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideNoopAnimations(),
        provideRouter([]),
        MessageService
      ]
    }).compileComponents();
  });

  afterEach(() => sessionStorage.clear());

  it(`should have the 'nat-kart' title`, () => {
    const fixture = TestBed.createComponent(AppComponent);
    expect(fixture.componentInstance.title).toEqual('nat-kart');
  });

  it('montre les pages d\'administration seulement à l\'organisateur', () => {
    const app = TestBed.createComponent(AppComponent).componentInstance;
    const routes = () => app.items().map(item => item['route']);
    expect(routes()).toEqual(['ranking', 'login']);

    TestBed.inject(AuthService).login('mot de passe').subscribe();
    TestBed.inject(HttpTestingController).expectOne('/api/admin/stats').flush({});

    expect(routes()).toContain('admin');
    expect(routes()).toContain('score-management');
    expect(routes()).not.toContain('login');
  });
});

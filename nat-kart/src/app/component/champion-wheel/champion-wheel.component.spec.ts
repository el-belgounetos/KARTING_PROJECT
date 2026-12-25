import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { MessageService } from 'primeng/api';

import { ChampionWheelComponent } from './champion-wheel.component';

describe('ChampionWheelComponent', () => {
  let component: ChampionWheelComponent;
  let fixture: ComponentFixture<ChampionWheelComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ChampionWheelComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]), MessageService]
    })
      .compileComponents();

    fixture = TestBed.createComponent(ChampionWheelComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});

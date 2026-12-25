import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { MessageService } from 'primeng/api';

import { ConsoleWheelComponent } from './console-wheel.component';

describe('ConsoleWheelComponent', () => {
  let component: ConsoleWheelComponent;
  let fixture: ComponentFixture<ConsoleWheelComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ConsoleWheelComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]), MessageService]
    })
      .compileComponents();

    fixture = TestBed.createComponent(ConsoleWheelComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});

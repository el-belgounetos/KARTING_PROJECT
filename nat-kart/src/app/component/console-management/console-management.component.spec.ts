import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { MessageService } from 'primeng/api';

import { ConsoleManagementComponent } from './console-management.component';

describe('ConsoleManagementComponent', () => {
  let component: ConsoleManagementComponent;
  let fixture: ComponentFixture<ConsoleManagementComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ConsoleManagementComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]), MessageService]
    })
      .compileComponents();

    fixture = TestBed.createComponent(ConsoleManagementComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});

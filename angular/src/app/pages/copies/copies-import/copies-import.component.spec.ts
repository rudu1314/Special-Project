import { ComponentFixture, TestBed } from '@angular/core/testing';

import { CopiesImportComponent } from './copies-import.component';

describe('CopiesImportComponent', () => {
  let component: CopiesImportComponent;
  let fixture: ComponentFixture<CopiesImportComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CopiesImportComponent]
    })
    .compileComponents();

    fixture = TestBed.createComponent(CopiesImportComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});

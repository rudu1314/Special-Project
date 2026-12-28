import { ComponentFixture, TestBed } from '@angular/core/testing';

import { CopiesEditComponent } from './copies-edit.component';

describe('CopiesEditComponent', () => {
  let component: CopiesEditComponent;
  let fixture: ComponentFixture<CopiesEditComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CopiesEditComponent]
    })
    .compileComponents();

    fixture = TestBed.createComponent(CopiesEditComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});

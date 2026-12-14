import { ComponentFixture, TestBed } from '@angular/core/testing';

import { CopiesCreateComponent } from './copies-create.component';

describe('CopiesCreateComponent', () => {
  let component: CopiesCreateComponent;
  let fixture: ComponentFixture<CopiesCreateComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CopiesCreateComponent]
    })
    .compileComponents();

    fixture = TestBed.createComponent(CopiesCreateComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});

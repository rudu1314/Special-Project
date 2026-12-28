import { Routes } from '@angular/router';
import { LlmComponent } from './llm/llm.component';

export const routes: Routes = [
  { path: '', component: LlmComponent },
  {
    path: 'login',
    loadComponent: () =>
      import('./pages/login/login.component').then((m) => m.LoginComponent),
  },
  {
  path: 'register',
  loadComponent: () =>
    import('./pages/register/register.component').then(
      (m) => m.RegisterComponent,
    ),
},
  {
    path: 'products',
    loadComponent: () =>
      import('./pages/products/products-list/products-list.component').then(
        (m) => m.ProductsListComponent,
      ),
  },
  {
    path: 'products/:id/editor',
    loadComponent: () => import('./pages/products/products-editor/products-editor.component').then(m => m.ProductsEditorComponent)
  },
  {
    path: 'products-editor',
    loadComponent: () =>
      import('./pages/products/products-editor/products-editor.component').then(
        (m) => m.ProductsEditorComponent,
      ),
  },
  {
    path: 'copies',
    loadComponent: () =>
      import('./pages/copies/copies-detail/copies-detail.component').then(
        (m) => m.CopiesDetailComponent,
      ),
  },
  {
    path: 'copies/:id/create',
    loadComponent: () => import('./pages/copies/copies-create/copies-create.component').then(m => m.CopiesCreateComponent)
  },
  {
  path: 'copies-edit',
  loadComponent: () =>
    import('./pages/copies/copies-edit/copies-edit.component')
      .then(m => m.CopiesEditComponent)
},
  {
    path: 'copies-create',
    loadComponent: () =>
      import('./pages/copies/copies-create/copies-create.component').then(
        (m) => m.CopiesCreateComponent,
      ),
  },
  {
    path: 'copies/:id/import',
    loadComponent: () => import('./pages/copies/copies-import/copies-import.component').then(m => m.CopiesImportComponent)
  },
  {
    path: 'copies-import',
    loadComponent: () =>
      import('./pages/copies/copies-import/copies-import.component').then(
        (m) => m.CopiesImportComponent,
      ),
  },
  {
    path: 'copies-history',
    loadComponent: () =>
      import('./pages/copies/copies-history/copies-history.component').then(
        (m) => m.CopiesHistoryComponent,
      ),
  },
  {
    path: 'review',
    loadComponent: () =>
      import('./pages/review/review-list/review-list.component').then(
        (m) => m.ReviewListComponent,
      ),
  },
  {
  path: 'review-detail/:id',
  loadComponent: () =>
    import('./pages/review/review-detail/review-detail.component').then(
      (m) => m.ReviewDetailComponent,
    ),
},
  {
    path: 'category',
    loadComponent: () =>
      import('./pages/admin/category/category.component').then(
        (m) => m.CategoryComponent,
      ),
  },
  {
    path: 'rules',
    loadComponent: () =>
      import('./pages/admin/rules/rules.component').then(
        (m) => m.RulesComponent,
      ),
  },
  {
    path: 'templates',
    loadComponent: () =>
      import('./pages/admin/templates/templates.component').then(
        (m) => m.TemplatesComponent,
      ),
  },
  { path: '', redirectTo: 'home', pathMatch: 'full' },
];

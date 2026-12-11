import { Routes } from '@angular/router';

export const routes: Routes = [
  {
    path: 'login',
    loadComponent: () => import('./pages/login/login.component').then(m => m.LoginComponent)
  },
  {
    path: 'products',
    loadComponent: () => import('./pages/products/products-list/products-list.component').then(m => m.ProductsListComponent)
  },
  {
    path: 'create',
    loadComponent: () => import('./pages/copies/create/create.component').then(m => m.CreateComponent)
  },
  {
    path: 'review',
    loadComponent: () => import('./pages/review/review.component').then(m => m.ReviewComponent)
  },
  {
    path: 'rules',
    loadComponent: () => import('./pages/admin/rules/rules.component').then(m => m.RulesComponent)
  },
  {
    path: 'templates',
    loadComponent: () => import('./pages/admin/templates/templates.component').then(m => m.TemplatesComponent)
  },
  { path: '', redirectTo: 'home', pathMatch: 'full' }

];


import { HttpInterceptorFn } from '@angular/common/http';

export const authInterceptor: HttpInterceptorFn = (req, next) => {

  const token = localStorage.getItem('abc_jwt_token');

  // 只處理目前 ABC 後端的 API
  const isBackendRequest = req.url.startsWith('http://localhost:8080/');

  // 登入及註冊不需要附加 Token
  const isAuthRequest = req.url.includes('/api/auth/login')
    || req.url.includes('/api/auth/register');

  if (token && isBackendRequest && !isAuthRequest) {
    const authReq = req.clone({
      setHeaders: {
        Authorization: `Bearer ${token}`
      }
    });

    return next(authReq);
  }

  return next(req);
};

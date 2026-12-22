export interface ProductOption {
  name: string;
  category: string;
  channel: 'ecommerce' | 'retail';
  channelLabel: string;
  creator: string;
  updatedAt: string;
  sellingPoints: string[];
  description: string;
}

const STORAGE_KEY = 'demo-products';

const SEED_PRODUCTS: ProductOption[] = [
  {
    name: '雙韻綠茶',
    category: '食品',
    channel: 'ecommerce',
    channelLabel: '電商',
    creator: '採購小王',
    updatedAt: '2026/12/01 17:00',
    sellingPoints: [],
    description: '',
  },
];

function loadProducts(): ProductOption[] {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw) as ProductOption[];
      if (Array.isArray(parsed) && parsed.length > 0) return parsed;
    }
  } catch {
    // 讀不到本機資料就用種子清單
  }
  return [...SEED_PRODUCTS];
}

/** 商品頁與第一頁共用同一份商品清單：在商品頁新增/修改，這裡同步，第一頁標題下拉也同步。 */
export const PRODUCTS: ProductOption[] = loadProducts();

export function saveProduct(product: ProductOption): void {
  const index = PRODUCTS.findIndex((item) => item.name === product.name);
  if (index >= 0) PRODUCTS[index] = product;
  else PRODUCTS.push(product);
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(PRODUCTS));
  } catch {
    // 存不進本機就只保留在本次開啟期間
  }
}

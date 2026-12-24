import { ActivatedRoute } from '@angular/router';
import { LlmComponent } from './llm.component';

describe('LlmComponent AI 修改', () => {
  it('只套用改寫內容，保留手動開始檢核', async () => {
    const component = new LlmComponent({} as ActivatedRoute);
    component.categories = [
      {
        id: 1,
        code: 'FOOD',
        name: '食品',
        readyToCheck: true,
        lawCount: 1,
        articleCount: 1,
        caseCount: 0,
      },
    ];
    component.selectedCategoryId = 1;
    component.title = '原標題';
    component.bulletsText = '原賣點';
    component.description = '原描述';
    component.result = {
      hasIssues: true,
      submittable: false,
      summary: { high: 1, medium: 0, hint: 0 },
      findings: [],
      disclaimer: '',
    };

    const fetchSpy = spyOn(window, 'fetch').and.returnValue(
      Promise.resolve(
        new Response(
          JSON.stringify({
            title: '新標題',
            bullets: ['新賣點'],
            description: '新描述',
          }),
          { status: 200 },
        ),
      ),
    );

    await component.rewriteAll();

    expect(fetchSpy).toHaveBeenCalledTimes(1);
    expect(fetchSpy.calls.mostRecent().args[0]).toBe('/api/v1/compliance/rewrite-all');
    expect(component.title).toBe('新標題');
    expect(component.bulletsText).toBe('新賣點');
    expect(component.description).toBe('新描述');
    expect(component.result).toBeNull();
    expect(component.status).toContain('請按「開始檢核」');
  });
});

"""Browser QA with synthetic camera and API fixtures; not a biometric accuracy test."""
import asyncio
import json
import os
from pathlib import Path
from playwright.async_api import async_playwright, expect

OUT = Path(__file__).resolve().parents[2] / '.cache' / 'face-qa'
OUT.mkdir(parents=True, exist_ok=True)
BASE = os.getenv('FACE_WEB_QA_URL', 'http://127.0.0.1:15173').rstrip('/')
USER = dict(id=9871, username='qa', nickname='演示用户', roleId=2, token='qa-access', permissions=[], dataScope='SELF')
TRACKS = """(() => {
  window.__qaTracks = [];
  const original = navigator.mediaDevices.getUserMedia.bind(navigator.mediaDevices);
  navigator.mediaDevices.getUserMedia = async (...args) => {
    const stream = await original(...args); window.__qaTracks.push(...stream.getTracks()); return stream;
  };
})()"""

async def main():
    checks = []
    async with async_playwright() as p:
        browser = await p.chromium.launch(headless=True, args=['--use-fake-device-for-media-stream','--use-fake-ui-for-media-stream'])
        context = await browser.new_context(viewport={'width':1440,'height':1100}, locale='zh-CN', permissions=['camera'])
        await context.add_init_script(TRACKS)
        page = await context.new_page()
        errors = []
        page.on('pageerror', lambda e: errors.append(str(e)))
        state = dict(quality=False, ready=True, registered=True, cleanup='NOT_REQUIRED', login_calls=0, enroll_calls=0, login_error=False, password_calls=0)

        async def api(route):
            path = route.request.url.split('/admin/',1)[-1].split('?',1)[0]
            data = None
            if path == 'user/face-readiness':
                data = dict(ready=state['ready'],enrollmentReady=True,demoMode=True,reason='演示模式：阈值未标定，仅用于课程演示')
            elif path == 'user/login':
                state['password_calls'] += 1
                await route.fulfill(json=dict(code=0,msg='QA: unexpected password login'))
                return
            elif path == 'user/face-detection':
                data = dict(faceCount=1,quality=state['quality'],boxes=[dict(x=.28,y=.15,width=.38,height=.6)],code='OK' if state['quality'] else 'TOO_DARK',message='画面合格，请保持面向摄像头' if state['quality'] else '光线偏暗，请移到明亮处')
            elif path == 'user/face-challenge':
                data = dict(challengeId='synthetic-qa-session',expiresIn='15')
            elif path == 'user/face-login':
                state['login_calls'] += 1
                assert len(route.request.post_data_json['frames']) == 3
                await asyncio.sleep(2)
                if state['login_error']:
                    await route.fulfill(json=dict(code=0,msg='人脸检索暂不可用，请使用密码登录'))
                    return
                data = dict(**USER,accessToken='qa-access',refreshToken='qa-refresh')
            elif path == 'user/face-template/detail':
                data = dict(registered=state['registered'],usable=state['registered'],indexStatus='READY' if state['registered'] else 'PENDING',cleanupStatus=state['cleanup'],enrollmentSource='SELF_CAMERA',consentedAt='2026-11-26T10:00:00',updatedAt='2026-11-26T10:05:00')
            elif path == 'user/face-events':
                data = [dict(action='LOGIN',result='SUCCESS',operator='本人',occurredAt='2026-11-26T10:06:00'),dict(action='SYNC',result='SUCCESS',operator='系统/未验证身份',occurredAt='2026-11-26T10:05:05'),dict(action='ENROLL',result='SUCCESS',operator='本人',occurredAt='2026-11-26T10:05:00')]
            elif path == 'user/face-template':
                if route.request.method == 'DELETE': state.update(registered=False,cleanup='PENDING')
                elif route.request.method == 'POST':
                    state['enroll_calls'] += 1
                    assert len(route.request.post_data_json['frames']) == 3
                    await asyncio.sleep(1)
                    state.update(registered=True,cleanup='NOT_REQUIRED')
            elif path == 'user/menus':
                data = dict(menus=[dict(menuId=1,menuName='工作台',path='/dashboard',component='dashboard/index',menuType='C',visible='1',children=[])],permissions=[])
            elif path == 'user/logout':
                assert route.request.headers.get('x-refresh-token') == 'qa-refresh'
            else:
                data = []
            try: await route.fulfill(json=dict(code=1,data=data))
            except Exception:
                pass  # A canceled request must not deliver stale state to the page.

        await page.route('**/admin/**', api)
        await page.goto(BASE + '/login?redirect=/account/security')
        await page.get_by_text('纯人脸',exact=True).click()
        await page.get_by_role('button',name='开启摄像头').click()
        await expect(page.locator('.camera-preview video')).to_be_visible()
        await expect(page.get_by_text('光线偏暗，请移到明亮处',exact=False)).to_be_visible()
        await page.screenshot(path=str(OUT/'login-detection.png'),full_page=True)
        checks.append('真实检测状态与归一化检测框展示（模拟检测结果）')
        state['quality'] = True
        await expect(page.locator('.scan-progress--verify')).to_be_visible(timeout=8000)
        assert await page.evaluate("window.__qaTracks.every(t=>t.readyState==='ended')")
        await page.screenshot(path=str(OUT/'login-verifying.png'),full_page=True)
        await page.wait_for_url('**/account/security')
        await expect(page.get_by_role('heading',name='人脸隐私中心')).to_be_visible()
        await expect(page.get_by_text('演示可用 · 阈值未标定',exact=True)).to_be_visible()
        await expect(page.get_by_role('heading',name='近期操作记录')).to_be_visible()
        assert state['login_calls'] == 1
        await page.screenshot(path=str(OUT/'privacy-center.png'),full_page=True)
        checks.append('三帧自动采集、核验期间关闭摄像头、成功进入隐私中心')
        await page.get_by_role('button',name='撤销人脸登录').click()
        await page.get_by_role('button',name='确定',exact=True).click()
        await expect(page.get_by_text('已停用 · 清理中',exact=True)).to_be_visible()
        await page.screenshot(path=str(OUT/'privacy-cleanup.png'),full_page=True)
        checks.append('撤销立即停用并显示异步清理中')
        state.update(registered=True,cleanup='NOT_REQUIRED',ready=False)
        await page.reload()
        await expect(page.get_by_text('登录未启用',exact=True)).to_be_visible()
        checks.append('模板已同步但登录关闭时，不显示可登录')
        # Consented camera enrollment collects actual frames and closes the camera.
        await page.locator('label.el-checkbox').click()
        await expect(page.get_by_role('checkbox')).to_be_checked()
        await page.get_by_role('button',name='开启摄像头').click()
        await expect(page.get_by_text('确认重新录入',exact=True)).to_be_visible(timeout=8000)
        await expect(page.get_by_role('checkbox')).to_be_disabled()
        await page.get_by_role('button',name='确定',exact=True).click()
        await expect(page.locator('.scan-progress--success')).to_be_visible(timeout=8000)
        assert state['enroll_calls'] == 1
        assert await page.evaluate("window.__qaTracks.every(t=>t.readyState==='ended')")
        checks.append('隐私中心授权录入自动采集三帧，确认期间锁定授权框，提交后释放相机')
        # Cancel while verification is pending; stale success may not sign in.
        await page.evaluate('localStorage.clear()')
        state['ready'] = True
        await page.goto(BASE+'/login')
        await page.get_by_text('纯人脸',exact=True).click()
        await page.get_by_role('button',name='开启摄像头').click()
        await expect(page.locator('.scan-progress--verify')).to_be_visible(timeout=8000)
        await page.get_by_role('button',name='取消采集').click()
        await page.wait_for_timeout(2400)
        assert '/login' in page.url
        assert await page.evaluate("localStorage.getItem('token') === null && window.__qaTracks.every(t=>t.readyState==='ended')")
        checks.append('核验期间取消后，迟到响应不登录且所有媒体轨道关闭')
        # A service failure offers retry, without leaving the camera active.
        state['login_error'] = True
        await page.get_by_role('button',name='开启摄像头').click()
        await expect(page.locator('.scan-progress--error')).to_be_visible(timeout=10000)
        await expect(page.get_by_role('button',name='重新识别')).to_be_visible()
        assert await page.evaluate("window.__qaTracks.every(t=>t.readyState==='ended')")
        checks.append('服务失败显示原因与重试入口，所有媒体轨道关闭')
        state['login_error'] = False
        state['quality'] = False
        await page.get_by_role('button',name='重新识别').click()
        await expect(page.locator('.camera-preview video')).to_be_visible()
        await page.get_by_text('密码',exact=True).click()
        assert await page.evaluate("window.__qaTracks.every(t=>t.readyState==='ended')")
        checks.append('切换密码登录立即释放相机')
        await page.get_by_text('纯人脸',exact=True).click()
        await page.get_by_role('button',name='开启摄像头').click()
        await expect(page.locator('.camera-preview video')).to_be_visible()
        await page.evaluate("Object.defineProperty(document, 'hidden', {configurable:true, value:true}); document.dispatchEvent(new Event('visibilitychange'))")
        assert await page.evaluate("window.__qaTracks.every(t=>t.readyState==='ended')")
        await page.evaluate("Object.defineProperty(document, 'hidden', {configurable:true, value:false}); document.dispatchEvent(new Event('visibilitychange'))")
        checks.append('页面隐藏立即释放相机')
        await page.evaluate("() => { window.__qaDeniedCalls = 0; navigator.mediaDevices.getUserMedia = async () => {window.__qaDeniedCalls += 1; throw new DOMException('denied', 'NotAllowedError')}; }")
        await page.get_by_role('button',name='开启摄像头').click()
        await expect(page.locator('.scan-progress--error')).to_be_visible()
        await expect(page.get_by_role('button',name='重新识别')).to_be_visible()
        checks.append('拒绝摄像头权限显示失败状态与重试入口')
        await page.set_viewport_size({'width':390,'height':844})
        await page.screenshot(path=str(OUT/'login-mobile.png'),full_page=True)
        overflow = await page.evaluate('document.documentElement.scrollWidth > innerWidth')
        assert not overflow, 'mobile horizontal overflow'
        checks.append('390px 页面无横向溢出')
        await page.get_by_text('账号 + 人脸',exact=True).click()
        await page.get_by_placeholder('请输入用户名').fill('qa')
        await page.get_by_placeholder('请输入用户名').press('Enter')
        await page.wait_for_function('window.__qaDeniedCalls === 2')
        assert state['password_calls'] == 0
        checks.append('人脸登录方式下回车启动采集，不提交密码登录')
        assert not errors, errors
        (OUT/'browser-results.json').write_text(json.dumps(dict(checks=checks,pageErrors=errors,usesSyntheticCamera=True,usesApiFixtures=True),ensure_ascii=False,indent=2),encoding='utf-8')
        print(json.dumps(dict(checks=checks,pageErrors=errors),ensure_ascii=False,indent=2))
        await browser.close()

asyncio.run(main())


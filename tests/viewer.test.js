import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import { after, before, test } from 'node:test'
import { chromium } from 'playwright-core'

const script = await readFile(new URL('../filters/attention.js', import.meta.url), 'utf8')
let browser
before(async () => {
  browser = await chromium.launch({ executablePath: process.env.CHROME_BIN || '/usr/bin/google-chrome' })
})
after(async () => browser?.close())

const cases = [
  ['m.youtube.com', '<ytm-browse id="feed">Grid</ytm-browse>', '/shorts/123', '/results?search_query=math'],
  ['www.facebook.com', '<div role="feed" id="feed">Posts</div>', '/reel/123', '/messages/t/123'],
  ['www.instagram.com', '<main><article id="feed">Post</article></main>', '/reels/123/', '/direct/inbox/'],
]
for (const [host, feed, short, useful] of cases) {
  test(host + ' hides the feed and short videos without losing search or messages', async t => {
    const page = await browser.newPage({ viewport: { width: 390, height: 844 } })
    t.after(() => page.close())
    // Exercise the bundled script in a real browser without reaching a site or using an account.
    await page.route('**/*', route => route.fulfill({
      contentType: 'text/html',
      body: '<!doctype html><body><nav>Search and messages</nav></body>',
    }))
    await page.goto('https://' + host)
    const language = host.startsWith('m.') ? 'en' : 'vi'
    const localized = script.replace('__ATTENTION_LANGUAGE__', language)
    await page.evaluate(localized)
    await page.evaluate(localized)
    assert.equal(await page.locator('#attention-filter').count(), 1)
    await page.evaluate(html => document.body.insertAdjacentHTML('beforeend', html), feed)
    assert.equal(await page.locator('#feed').isVisible(), false)
    assert.equal(await page.locator('nav').isVisible(), true)

    const go = path => page.evaluate(path => history.pushState({}, '', path), path)
    await go(short)
    await page.locator('#attention-pause').waitFor({ timeout: 3000 })
    assert.equal(await page.locator('#attention-pause a').textContent(), language === 'vi' ? 'Về trang chủ' : 'Go home')
    assert.equal(await page.locator('nav').isVisible(), false)
    await go(useful)
    await page.locator('#feed').waitFor({ timeout: 3000 })
    assert.equal(await page.locator('#attention-pause').count(), 0)
    assert.equal(await page.locator('nav').isVisible(), true)
    await page.goBack()
    await page.locator('#attention-pause').waitFor({ timeout: 3000 })
    await page.goBack()
    await page.locator('nav').waitFor({ timeout: 3000 })
    assert.equal(await page.locator('#feed').isVisible(), false)
  })
}

test('ignore unrelated origins and insecure pages', async t => {
  const page = await browser.newPage()
  t.after(() => page.close())
  await page.route('**/*', route => route.fulfill({ contentType: 'text/html', body: '<p>Content</p>' }))
  for (const url of ['https://youtube.com.example.org/shorts/7', 'http://facebook.com/reel/7']) {
    await page.goto(url)
    await page.evaluate(script)
    assert.equal(await page.locator('#attention-filter').count(), 0)
    assert.equal(await page.locator('p').isVisible(), true)
  }
})

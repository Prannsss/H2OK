// usage: node render.js in.svg out.png size [bg]
const { chromium } = require('playwright');
const fs = require('fs');
(async () => {
  const [inp, out, sizeS, bg] = process.argv.slice(2);
  const size = parseInt(sizeS || '1024', 10);
  const svg = fs.readFileSync(inp, 'utf8');
  const browser = await chromium.launch();
  const page = await browser.newPage({ viewport: { width: size, height: size }, deviceScaleFactor: 1 });
  await page.setContent(`<html><body style="margin:0;background:${bg || 'transparent'}">
    <div style="width:${size}px;height:${size}px">${svg.replace('<svg ', `<svg width="${size}" height="${size}" `)}</div></body></html>`);
  await page.screenshot({ path: out, omitBackground: !bg, clip: { x: 0, y: 0, width: size, height: size } });
  await browser.close();
})();

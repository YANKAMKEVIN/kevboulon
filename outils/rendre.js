// Rend des SVG en PNG avec Chromium (Playwright). Usage : node outils/rendre.js travaux.json
// travaux.json : [{ "svg": "<svg…>", "taille": 512, "sortie": "chemin.png" }, …]
const { chromium } = require('playwright');
const fs = require('fs');

(async () => {
  const jobs = JSON.parse(fs.readFileSync(process.argv[2], 'utf8'));
  const browser = await chromium.launch();
  const page = await browser.newPage();
  for (const job of jobs) {
    await page.setViewportSize({ width: job.taille, height: job.taille });
    await page.setContent(
      `<style>html,body{margin:0;background:transparent}svg{display:block;width:${job.taille}px;height:${job.taille}px}</style>${job.svg}`,
    );
    await page.screenshot({ path: job.sortie, omitBackground: true });
  }
  await browser.close();
})();

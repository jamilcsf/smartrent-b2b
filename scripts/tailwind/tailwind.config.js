// Gera src/main/resources/static/css/tailwind.css (substitui o CDN cdn.tailwindcss.com). Ver scripts/tailwind/LEIAME.md.
module.exports = {
  content: [
    '../../src/main/resources/static/**/*.html',
    '../../src/main/resources/static/js/**/*.js'
  ],
  theme: { extend: {} },
  plugins: []
};

# Tailwind compilado

As páginas usam `static/css/tailwind.css` (gerado, versionado) em vez do CDN `cdn.tailwindcss.com`.
Sempre que usar uma classe Tailwind nova em HTML ou JS, regenere o arquivo (precisa de Node):

```powershell
cd scripts/tailwind
npx --yes tailwindcss@3.4.17 -c tailwind.config.js -i entrada.css -o ../../src/main/resources/static/css/tailwind.css --minify
```

- Versão 3.x de propósito: é a mesma linha do CDN antigo, então o visual não muda.
- O Tailwind só inclui classes escritas por inteiro no texto. `'bg-' + cor` não funciona; escreva `'bg-blue-50'`.

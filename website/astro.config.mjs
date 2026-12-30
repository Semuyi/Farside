import { defineConfig } from 'astro/config';
import fumadocs, { serializeSitemap } from '@fumadocs/astro';
import sitemap from '@astrojs/sitemap';
import tailwindcss from '@tailwindcss/vite';

export default defineConfig({
  site: 'https://semuyi.github.io',
  base: '/Farside/',
  trailingSlash: 'always',
  integrations: [fumadocs({
    components: './src/components/mdx.tsx',
    collections: { docs: { dir: 'src/content/docs' } },
  }), sitemap({ serialize: serializeSitemap })],
  vite: { plugins: [tailwindcss()] },
});

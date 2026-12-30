import { getCollection } from 'astro:content';
import { toFumadocsSource } from '@fumadocs/astro/source';
import { loader } from 'fumadocs-core/source';
import { defineI18n } from 'fumadocs-core/i18n';

const i18n = defineI18n({
  languages: ['zh', 'en'],
  defaultLanguage: 'zh',
  hideLocale: 'default-locale',
  parser: 'dir',
  fallbackLanguage: null,
});

const base = import.meta.env.BASE_URL;
export const source = loader(
  toFumadocsSource(await getCollection('docs'), await getCollection('meta')),
  {
    i18n,
    baseUrl: base + 'guide',
    url: (slugs, lang) => base + (lang === 'en' ? 'en/' : '') + 'guide/' + slugs.join('/') + '/',
  },
);

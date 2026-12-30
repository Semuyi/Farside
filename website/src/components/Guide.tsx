import type { ComponentProps, ReactNode } from 'react';
import type { TOCItemType } from 'fumadocs-core/toc';
import { type SerializedPageTree, useFumadocsLoader } from 'fumadocs-core/source/client';
import { RootProvider } from 'fumadocs-ui/provider/astro';
import { DocsLayout } from 'fumadocs-ui/layouts/docs';
import { DocsDescription, DocsPage, DocsTitle } from 'fumadocs-ui/layouts/docs/page';
import { ChevronRight } from 'lucide-react';
import Search from './Search';
import { chinese } from '../lib/chinese';

interface Props {
  pathname: string;
  lang: string;
  slug: string;
  tree: SerializedPageTree;
  title: string;
  description?: string;
  toc: TOCItemType[];
  children?: ReactNode;
}

const base = import.meta.env.BASE_URL;
const locales = [{ locale: 'zh', name: '简体中文' }, { locale: 'en', name: 'English' }];

// Fumadocs 会去掉末尾斜杠，静态站点按目录访问文档。
function guideURL(url: string) {
  if (!url.startsWith(base)) return url;
  const path = new URL(url, 'https://semuyi.github.io');
  if (path.pathname.includes('/guide/') && !path.pathname.endsWith('/')) path.pathname += '/';
  return path.pathname + path.search + path.hash;
}

function GuideLink({ href, prefetch: _, ...props }: ComponentProps<'a'> & { prefetch?: boolean }) {
  return <a {...props} href={href && guideURL(href)} />;
}

export default function Guide({ pathname, lang, slug, tree, title, description, toc, children }: Props) {
  const pages = useFumadocsLoader({ tree });
  const en = lang === 'en';
  const home = base + (en ? 'en/' : '');
  const intro = slug === 'install' || slug === 'faq';
  return (
    <RootProvider pathname={pathname} theme={{ storageKey: 'farside-theme' }}
      components={{ Link:GuideLink }} navigate={url => window.location.assign(guideURL(url))}
      search={{ SearchDialog: Search }}
      i18n={{
        locale:lang, locales, translations:en ? {} : chinese,
        onLocaleChange: next => {
          window.location.assign(base + (next === 'en' ? 'en/' : '') + 'guide/' + slug + '/');
        },
      }}>
      <DocsLayout tree={pages.tree} githubUrl="https://github.com/Semuyi/Farside"
        nav={{ url:home, title:<span className="flex items-center gap-2.5 text-xl font-extrabold tracking-tight">
          <img src={base+'icon.png'} width={34} height={34} alt="" className="rounded-[27%]"/>Farside
        </span> }}>
        <DocsPage className={slug} toc={toc} tableOfContent={{ style: 'clerk' }} breadcrumb={{enabled:false}} footer={{className:'more-guides'}}>
          <div className="guide-title">
            <div className="mb-6 flex items-center gap-2 text-sm font-medium text-fd-muted-foreground">
              <a className="hover:text-fd-foreground" href={home}>Farside</a>
              <ChevronRight size={14}/>
              {intro ? (en?'Get started':'入门') : (en?'Rear display':'背屏功能')}
            </div>
            <DocsTitle className="font-semibold tracking-tight">{title}</DocsTitle>
            <DocsDescription className="mt-4 mb-0 text-base leading-7 sm:text-lg">{description}</DocsDescription>
          </div>
          {children}
        </DocsPage>
      </DocsLayout>
    </RootProvider>
  );
}

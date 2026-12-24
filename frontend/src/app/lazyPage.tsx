import { lazy, Suspense, type ComponentType } from 'react';
import { Spinner } from '@/components/ui';

/**
 * A page that is downloaded when it is first opened, so the app itself starts faster. The service worker stores every
 * page after the first visit, so they also open without a connection.
 */
export function lazyPage<K extends string>(load: () => Promise<Record<K, ComponentType>>, name: K) {
  const Page = lazy<ComponentType>(async () => ({ default: (await load())[name] }));
  return <Suspense fallback={<Spinner />}><Page /></Suspense>;
}

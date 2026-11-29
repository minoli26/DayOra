import { useQuery } from '@tanstack/react-query';
import { txApi } from './api';

export const useCategories = (includeHidden = false) =>
  useQuery({ queryKey: ['categories', includeHidden], queryFn: () => txApi.categories(includeHidden), staleTime: 5 * 60_000 });

export const useWallets = () => useQuery({ queryKey: ['wallets'], queryFn: txApi.wallets });

export const useFavourites = () => useQuery({ queryKey: ['favourites'], queryFn: txApi.favourites });

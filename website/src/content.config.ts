import { defineCollection } from 'astro:content';
import { z } from 'astro/zod';
import { repoDocumentsLoader } from '@/modules/documents/documents.loader';

const documents = defineCollection({
  loader: repoDocumentsLoader(),
  schema: z.object({ file: z.string(), title: z.string().min(1) }),
});

export const collections = { documents };

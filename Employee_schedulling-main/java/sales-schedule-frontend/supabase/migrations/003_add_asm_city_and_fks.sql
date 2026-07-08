-- Migration to add city to ASMs and foreign keys for joins

ALTER TABLE public.asms ADD COLUMN IF NOT EXISTS city text;

-- Add foreign keys to allow Supabase PostgREST nested queries
ALTER TABLE public.dealer_visits 
  ADD CONSTRAINT fk_dealer_visits_dealer 
  FOREIGN KEY (dealer_id) REFERENCES public.dealers(dealer_id) ON DELETE CASCADE;

ALTER TABLE public.dealer_visits 
  ADD CONSTRAINT fk_dealer_visits_asm 
  FOREIGN KEY (asm_id) REFERENCES public.asms(asm_id) ON DELETE CASCADE;

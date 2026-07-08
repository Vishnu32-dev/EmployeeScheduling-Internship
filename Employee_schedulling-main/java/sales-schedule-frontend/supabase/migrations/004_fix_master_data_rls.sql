-- Migration to allow authenticated users to read master data

-- Drop the old strict admin-only policies
DROP POLICY IF EXISTS "dealers_admin" ON public.dealers;
DROP POLICY IF EXISTS "asms_admin" ON public.asms;
DROP POLICY IF EXISTS "rsms_admin" ON public.rsms;
DROP POLICY IF EXISTS "chs_admin" ON public.cluster_heads;
DROP POLICY IF EXISTS "zds_admin" ON public.zonal_distributors;

-- Create policies that allow ALL authenticated users to SELECT, but only admins to INSERT/UPDATE/DELETE
CREATE POLICY "dealers_select_auth" ON public.dealers FOR SELECT USING (auth.role() = 'authenticated');
CREATE POLICY "dealers_modify_admin" ON public.dealers FOR ALL USING (public.is_admin()) WITH CHECK (public.is_admin());

CREATE POLICY "asms_select_auth" ON public.asms FOR SELECT USING (auth.role() = 'authenticated');
CREATE POLICY "asms_modify_admin" ON public.asms FOR ALL USING (public.is_admin()) WITH CHECK (public.is_admin());

CREATE POLICY "rsms_select_auth" ON public.rsms FOR SELECT USING (auth.role() = 'authenticated');
CREATE POLICY "rsms_modify_admin" ON public.rsms FOR ALL USING (public.is_admin()) WITH CHECK (public.is_admin());

CREATE POLICY "chs_select_auth" ON public.cluster_heads FOR SELECT USING (auth.role() = 'authenticated');
CREATE POLICY "chs_modify_admin" ON public.cluster_heads FOR ALL USING (public.is_admin()) WITH CHECK (public.is_admin());

CREATE POLICY "zds_select_auth" ON public.zonal_distributors FOR SELECT USING (auth.role() = 'authenticated');
CREATE POLICY "zds_modify_admin" ON public.zonal_distributors FOR ALL USING (public.is_admin()) WITH CHECK (public.is_admin());

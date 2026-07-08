"use client";

import { useEffect, useState } from "react";
import { createClient } from "@/lib/supabase/client";
import { Tabs, TabList, TabPanel, TabTrigger } from "@/components/ui/tabs";
import { ScheduleTable } from "@/components/schedule/ScheduleTable";
import { EscalationForm } from "@/components/forms/EscalationForm";
import { OrderForm } from "@/components/forms/OrderForm";
import { ComplaintForm } from "@/components/forms/ComplaintForm";

export default function DealerDashboardPage() {
  const supabase = createClient();
  const [dealerId, setDealerId] = useState("");
  const [rows, setRows] = useState<Record<string, unknown>[]>([]);
  const [complaints, setComplaints] = useState<Record<string, unknown>[]>([]);

  useEffect(() => {
    (async () => {
      const {
        data: { user },
      } = await supabase.auth.getUser();
      if (!user) return;
      const { data: profile } = await supabase.from("profiles").select("role_id").eq("id", user.id).single();
      setDealerId(profile?.role_id ?? "");
    })();
  }, [supabase]);

  const loadVisits = async () => {
    if (!dealerId) return;
    const { data } = await supabase
      .from("dealer_visits")
      .select("*")
      .eq("dealer_id", dealerId)
      .order("visit_date", { ascending: true });
    setRows(data ?? []);
  };

  const loadComplaints = async () => {
    if (!dealerId) return;
    const { data } = await supabase
      .from("complaints")
      .select("*")
      .eq("dealer_id", dealerId)
      .order("created_at", { ascending: false });
    setComplaints(data ?? []);
  };

  useEffect(() => {
    void loadVisits();
    void loadComplaints();
  }, [dealerId]);

  useEffect(() => {
    if (!dealerId) return;
    const ch = supabase
      .channel(`dealer-${dealerId}`)
      .on(
        "postgres_changes",
        { event: "*", schema: "public", table: "dealer_visits", filter: `dealer_id=eq.${dealerId}` },
        () => void loadVisits(),
      )
      .subscribe();
    return () => void supabase.removeChannel(ch);
  }, [supabase, dealerId]);

  return (
    <Tabs defaultValue="sched">
      <TabList>
        <TabTrigger value="sched">My schedule</TabTrigger>
        <TabTrigger value="orders">Daily orders</TabTrigger>
        <TabTrigger value="esc">Escalations</TabTrigger>
        <TabTrigger value="cmp">Complaints</TabTrigger>
      </TabList>
      <TabPanel value="sched">
        <ScheduleTable
          columns={[
            { key: "visit_date", label: "Date" },
            { key: "start_time", label: "Start" },
            { key: "duration_min", label: "Min" },
            { key: "asm_id", label: "ASM" },
          ]}
          rows={rows as never}
        />
      </TabPanel>
      <TabPanel value="orders">{dealerId && <OrderForm dealerId={dealerId} />}</TabPanel>
      <TabPanel value="esc">{dealerId && <EscalationForm raisedByRole="dealer" raisedById={dealerId} />}</TabPanel>
      <TabPanel value="cmp">
        {dealerId && <ComplaintForm dealerId={dealerId} />}
        <h3 className="mt-6 font-semibold">History</h3>
        <ScheduleTable
          columns={[
            { key: "description", label: "Description" },
            { key: "status", label: "Status" },
            { key: "created_at", label: "When" },
          ]}
          rows={complaints as never}
        />
      </TabPanel>
    </Tabs>
  );
}

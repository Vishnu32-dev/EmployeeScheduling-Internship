import { CsvUploadPanel } from "@/components/admin/CsvUploadPanel";
import { ScheduleViewer } from "@/components/admin/ScheduleViewer";
import { SolveControls } from "@/components/admin/SolveControls";

export default function AdminDashboardPage() {
  return (
    <div className="space-y-6">
      <SolveControls />
      <CsvUploadPanel />
      <ScheduleViewer />
    </div>
  );
}

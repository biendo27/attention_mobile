import DeviceActivity
import SwiftUI

@main
struct UsageReport: DeviceActivityReportExtension {
    var body: some DeviceActivityReportScene {
        TotalsScene(context: .init("usage-vi")) { TotalsView(days: $0, vi: true) }
        TotalsScene(context: .init("usage-en")) { TotalsView(days: $0, vi: false) }
    }
}

struct UsageDay: Identifiable {
    let id: Date
    let seconds: TimeInterval
}

struct TotalsScene: DeviceActivityReportScene {
    let context: DeviceActivityReport.Context
    let content: ([UsageDay]) -> TotalsView

    func makeConfiguration(representing data: DeviceActivityResults<DeviceActivityData>) async -> [UsageDay] {
        var totals: [Date: TimeInterval] = [:]
        for await device in data {
            for await segment in device.activitySegments {
                let day = Calendar.current.startOfDay(for: segment.dateInterval.start)
                for await category in segment.categories {
                    for await application in category.applications {
                        totals[day, default: 0] += application.totalActivityDuration
                    }
                }
            }
        }
        return totals.map { UsageDay(id: $0.key, seconds: $0.value) }.sorted { $0.id < $1.id }
    }
}

struct TotalsView: View {
    let days: [UsageDay]
    let vi: Bool
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        let colors = LakeColors(systemDark: scheme == .dark)
        let largest = days.map(\.seconds).max() ?? 0
        let ceiling = max(1_800, ceil(largest / 1_800) * 1_800)
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                Label(vi ? "Ứng dụng đã chọn" : "Selected apps", systemImage: "chart.bar.fill")
                    .font(.headline).foregroundStyle(Color(uiColor: colors.accent))
                if days.isEmpty {
                    Text(vi ? "Chưa có dữ liệu trong khoảng này." : "No measurements for this period.")
                        .foregroundStyle(Color(uiColor: colors.secondary))
                } else {
                    Text(duration(days.reduce(0) { $0 + $1.seconds })).font(.largeTitle.bold()).monospacedDigit()
                    ForEach(days) { day in
                        VStack(spacing: 10) {
                            HStack {
                                Text(day.id, style: .date)
                                Spacer()
                                Text(duration(day.seconds)).fontWeight(.semibold).monospacedDigit()
                            }
                            ProgressView(value: day.seconds, total: ceiling)
                                .tint(Color(uiColor: colors.accent)).accessibilityHidden(true)
                        }.accessibilityElement(children: .combine)
                    }
                    Text(vi ? "Tổng chỉ gồm những ngày có dữ liệu từ Screen Time."
                         : "Only days reported by Screen Time are included.")
                        .font(.footnote).foregroundStyle(Color(uiColor: colors.secondary))
                }
            }.padding(22).frame(maxWidth: .infinity, alignment: .leading)
                .foregroundStyle(Color(uiColor: colors.ink))
        }.background(Color(uiColor: colors.paper))
            .environment(\.locale, Locale(identifier: vi ? "vi_VN" : "en_US"))
    }

    private func duration(_ seconds: TimeInterval) -> String {
        let minutes = seconds > 0 && seconds < 60 ? "<1" : String(Int(seconds) / 60)
        return minutes + (vi ? " phút" : " min")
    }
}

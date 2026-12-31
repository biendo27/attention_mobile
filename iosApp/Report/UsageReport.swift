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
    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            if days.isEmpty {
                Text(vi ? "Chưa có dữ liệu" : "No activity data available")
            } else {
                Text(duration(days.reduce(0) { $0 + $1.seconds })).font(.largeTitle.bold())
                ForEach(days) { day in
                    HStack {
                        Text(day.id, style: .date)
                        Spacer()
                        Text(duration(day.seconds)).monospacedDigit()
                    }
                    ProgressView(value: day.seconds, total: max(1, days.map(\.seconds).max() ?? 1))
                }
            }
        }.padding()
    }

    private func duration(_ seconds: TimeInterval) -> String {
        let minutes = seconds > 0 && seconds < 60 ? "<1" : String(Int(seconds) / 60)
        return minutes + (vi ? " phút" : " min")
    }
}

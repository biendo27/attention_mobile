import SwiftUI
import WidgetKit

struct GoalEntry: TimelineEntry {
    let date: Date
    let goal: String?
    let vi: Bool
}

struct GoalProvider: TimelineProvider {
    func placeholder(in context: Context) -> GoalEntry {
        GoalEntry(date: Date(), goal: nil, vi: true)
    }

    func getSnapshot(in context: Context, completion: @escaping (GoalEntry) -> Void) {
        completion(context.isPreview ? placeholder(in: context) : entry())
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<GoalEntry>) -> Void) {
        let current = entry()
        let midnight = Calendar.current.dateInterval(of: .day, for: current.date)?.end
            ?? current.date.addingTimeInterval(60)
        let reset = GoalEntry(date: midnight, goal: nil, vi: current.vi)
        completion(Timeline(entries: [current, reset], policy: .atEnd))
    }

    private func entry() -> GoalEntry {
        let date = Date()
        let state = (try? Vault.snapshot()) ?? Snapshot()
        return GoalEntry(date: date, goal: state.visibleGoal(at: date), vi: state.language == "vi")
    }
}

struct GoalView: View {
    let entry: GoalEntry
    var content: some View {
        VStack(alignment: .leading, spacing: 8) {
            Label("Attention", systemImage: "leaf.fill").font(.caption.bold()).foregroundStyle(.teal)
            Text(entry.goal ?? (entry.vi ? "Ưu tiên hôm nay" : "Today's priority"))
                .font(.headline).lineLimit(3).privacySensitive()
            Spacer()
            Label(entry.vi ? "Tập trung" : "Start Focus", systemImage: "play.fill").font(.callout.bold())
        }.frame(maxWidth: .infinity, alignment: .leading)
            .widgetURL(URL(string: "attention://focus"))
    }

    var body: some View {
        if #available(iOS 17, *) {
            content.containerBackground(.background, for: .widget)
        } else { content.padding() }
    }
}

@main
struct GoalWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "Goal", provider: GoalProvider()) { GoalView(entry: $0) }
            .configurationDisplayName("Attention")
            .description("Ưu tiên hôm nay · Today's priority")
            .supportedFamilies([.systemSmall, .systemMedium])
    }
}

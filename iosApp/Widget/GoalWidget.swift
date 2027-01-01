import SwiftUI
import WidgetKit

struct GoalEntry: TimelineEntry {
    let date: Date
    let goal: String?
    let vi: Bool
    let appearance: String?
    let action: String
    let running: Bool

    init(at date: Date, state: Snapshot) {
        self.date = date
        vi = state.language == "vi"
        appearance = state.appearance
        goal = state.visibleGoal(at: date).map { (state.goalDone == true ? "✓ " : "") + $0 }
        let timer = state.timer
        if timer.pausedMs > 0 {
            action = state.text("Đã tạm dừng", "Paused")
            running = true
            return
        }
        let end = timer.endMs
        let breakEnd = end + Int64(state.breakMinutes ?? 5) * 60_000
        let focusing = timer.phase == "FOCUS" && end > date.milliseconds
        let resting = (timer.phase == "BREAK" && end > date.milliseconds)
            || (timer.phase == "FOCUS" && !focusing && breakEnd > date.milliseconds)
        running = focusing || resting
        if running {
            let finish = resting && timer.phase == "FOCUS" ? breakEnd : end
            let time = Date(timeIntervalSince1970: Double(finish) / 1_000)
            let phase = focusing ? state.text("Tập trung", "Focus") : state.text("Nghỉ", "Break")
            action = phase + state.text(" đến ", " until ") + time.formatted(date: .omitted, time: .shortened)
        } else {
            let length = state.focusMinutes ?? 25
            action = state.text("Tập trung · \(length) phút", "Focus · \(length) min")
        }
    }
}

struct GoalProvider: TimelineProvider {
    func placeholder(in context: Context) -> GoalEntry { GoalEntry(at: Date(), state: Snapshot()) }

    func getSnapshot(in context: Context, completion: @escaping (GoalEntry) -> Void) {
        let state = context.isPreview ? Snapshot() : ((try? Vault.snapshot()) ?? Snapshot())
        completion(GoalEntry(at: Date(), state: state))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<GoalEntry>) -> Void) {
        let now = Date()
        let state = (try? Vault.snapshot()) ?? Snapshot()
        let midnight = Calendar.current.dateInterval(of: .day, for: now)?.end ?? now.addingTimeInterval(60)
        var dates: Set<Date> = [now, midnight]
        let timer = state.timer
        if timer.phase != "IDLE" && timer.pausedMs == 0 {
            let finish = Date(timeIntervalSince1970: Double(timer.endMs) / 1_000)
            if finish > now { dates.insert(finish) }
            let restEnd = finish.addingTimeInterval(Double(state.breakMinutes ?? 5) * 60)
            if timer.phase == "FOCUS" && restEnd > now { dates.insert(restEnd) }
        }
        let entries = dates.sorted().map { GoalEntry(at: $0, state: state) }
        completion(Timeline(entries: entries, policy: .atEnd))
    }
}

struct GoalView: View {
    let entry: GoalEntry
    @Environment(\.widgetFamily) private var family
    @Environment(\.colorScheme) private var scheme
    private var colors: LakeColors { LakeColors(entry.appearance, systemDark: scheme == .dark) }

    private var summary: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 6) {
                Image("AttentionMark").resizable().frame(width: 21, height: 21).accessibilityHidden(true)
                Text("Attention").font(.subheadline.weight(.semibold)).lineLimit(1)
            }.foregroundStyle(Color(uiColor: colors.accent))
            Text(entry.goal ?? (entry.vi ? "Ưu tiên hôm nay" : "Today’s priority"))
                .font(.system(.headline, design: .serif))
                .lineLimit(family == .systemSmall ? 2 : 3).minimumScaleFactor(0.83)
                .foregroundStyle(Color(uiColor: colors.ink)).privacySensitive()
        }.frame(maxWidth: .infinity, alignment: .leading)
    }

    private var button: some View {
        VStack(spacing: 7) {
            Image(systemName: entry.running ? "clock.fill" : "play.circle.fill").font(.title)
                .foregroundStyle(Color(uiColor: colors.amber)).accessibilityHidden(true)
            Text(entry.action).font(.subheadline.weight(.semibold)).monospacedDigit()
                .lineLimit(3).minimumScaleFactor(0.8).multilineTextAlignment(.center)
                .foregroundStyle(Color(uiColor: colors.cream))
        }.padding(8).frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(Color(uiColor: colors.forest), in: RoundedRectangle(cornerRadius: 16))
    }

    @ViewBuilder private var content: some View {
        if family == .systemSmall {
            VStack(alignment: .leading, spacing: 6) {
                summary
                Spacer(minLength: 0)
                HStack(spacing: 5) {
                    Image(systemName: entry.running ? "clock.fill" : "play.fill").accessibilityHidden(true)
                    Text(entry.action).lineLimit(2).minimumScaleFactor(0.78).monospacedDigit()
                }.font(.caption.bold()).foregroundStyle(Color(uiColor: colors.forest))
                    .frame(maxWidth: .infinity, minHeight: 30).padding(4)
                    .background(Color(uiColor: colors.amber), in: RoundedRectangle(cornerRadius: 12))
            }
        } else {
            HStack(spacing: 12) {
                summary
                button
            }
        }
    }

    var body: some View {
        Group {
            if #available(iOS 17, *) {
                content.containerBackground(Color(uiColor: colors.paper), for: .widget)
            } else {
                content.padding().background(Color(uiColor: colors.paper))
            }
        }.widgetURL(URL(string: "attention://focus"))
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

import SwiftUI
import KhmerCore

struct ThemesView: View {
    @EnvironmentObject var model: AppModel
    private let themes = ThemeCatalog.shared.all()
    private let columns = [GridItem(.adaptive(minimum: 260), spacing: 16)]

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text(model.t("themes_mode")).font(.headline)
                Picker(model.t("themes_mode"), selection: Binding(get: { model.themeMode }, set: model.setThemeMode)) {
                    Text(model.t("themes_system")).tag("system")
                    Text(model.t("themes_light")).tag("light")
                    Text(model.t("themes_dark")).tag("dark")
                    Text(model.t("themes_fixed")).tag("fixed")
                }
                .pickerStyle(.segmented)

                LazyVGrid(columns: columns, spacing: 16) {
                    ForEach(themes, id: \.id) { theme in
                        Button { model.choose(theme) } label: { card(theme) }
                            .buttonStyle(.plain)
                    }
                }
            }
            .padding()
        }
        .navigationTitle(model.t("tab_themes"))
    }

    private func card(_ theme: Theme) -> some View {
        let inUse = model.isInUse(theme)
        return VStack(alignment: .leading, spacing: 6) {
            ThemePreview(palette: ThemeCatalog.shared.palette(theme: theme))
                .clipShape(RoundedRectangle(cornerRadius: 12))
                .overlay(RoundedRectangle(cornerRadius: 12).stroke(inUse ? Color.accentColor : Color.secondary.opacity(0.3), lineWidth: inUse ? 3 : 1))
            HStack {
                Text(ThemeCatalog.shared.name(theme: theme, language: model.language)).font(.subheadline)
                Spacer()
                if inUse { Text(model.t("themes_active")).font(.caption).foregroundColor(.accentColor) }
            }
        }
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(inUse ? .isSelected : [])
    }
}


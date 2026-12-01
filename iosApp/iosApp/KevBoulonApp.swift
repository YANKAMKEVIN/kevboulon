import SwiftUI
import ComposeApp

/// Coquille iOS : toute l'interface est le jeu partagé (Compose Multiplatform), bord à bord.
@main
struct KevBoulonApp: App {
    var body: some Scene {
        WindowGroup {
            GameView()
                .ignoresSafeArea()
                .preferredColorScheme(.light)
        }
    }
}

struct GameView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

import ComposeApp
import SwiftUI
import UIKit

struct ComposeView: UIViewControllerRepresentable {

    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}


struct ContentView: View {

   let deeplinkHandler = DeepLinkHandler()

    var body: some View {
        ComposeView()
            .ignoresSafeArea(.all)  // Compose has own insets handler
            .onOpenURL { deeplink in
               deeplinkHandler.handle(deepLink: deeplink.absoluteString)
            }
    }
}

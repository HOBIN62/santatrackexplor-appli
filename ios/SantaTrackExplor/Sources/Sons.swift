import AVFoundation
import SwiftUI

/// Sons de l'appli Android : musique du village, « Ho ho ho ! » et grelots du traîneau.
final class Sons: ObservableObject {
    static let partage = Sons()

    @Published var muet: Bool = UserDefaults.standard.bool(forKey: "muet") {
        didSet {
            UserDefaults.standard.set(muet, forKey: "muet")
            if muet { musique?.pause(); grelots?.pause() } else if villageActif { jouerMusique() }
        }
    }

    private var musique: AVAudioPlayer?
    private var hoho: AVAudioPlayer?
    private var grelots: AVAudioPlayer?
    private var villageActif = false

    private init() {
        try? AVAudioSession.sharedInstance().setCategory(.playback, options: [.mixWithOthers])
        try? AVAudioSession.sharedInstance().setActive(true)
        musique = lecteur("village_music", "m4a", boucle: true, volume: 0.6)
        hoho = lecteur("ho_ho_ho", "mp3", boucle: false, volume: 0.8)
        grelots = lecteur("sleighbells", "m4a", boucle: true, volume: 0.25)
    }

    private func lecteur(_ nom: String, _ ext: String, boucle: Bool, volume: Float) -> AVAudioPlayer? {
        guard let url = Bundle.main.url(forResource: nom, withExtension: ext),
              let p = try? AVAudioPlayer(contentsOf: url) else { return nil }
        p.numberOfLoops = boucle ? -1 : 0
        p.volume = volume
        p.prepareToPlay()
        return p
    }

    // Village
    func entrerVillage() { villageActif = true; jouerMusique() }
    func quitterVillage() { villageActif = false; musique?.pause() }
    private func jouerMusique() { if !muet, musique?.isPlaying == false { musique?.play() } }

    // Suivi
    func hoHoHo() {
        guard !muet, let h = hoho, !h.isPlaying else { return }
        h.currentTime = 0
        h.play()
    }
    func demarrerGrelots() { if !muet, grelots?.isPlaying == false { grelots?.play() } }
    func arreterGrelots() { grelots?.pause() }
}

/// Bouton haut-parleur (comme le bouton « muet » de la barre d'Android).
struct BoutonSon: View {
    @ObservedObject var sons = Sons.partage
    var body: some View {
        Button { sons.muet.toggle() } label: {
            Image(systemName: sons.muet ? "speaker.slash.fill" : "speaker.wave.2.fill")
                .font(.system(size: 20))
                .foregroundColor(.white)
                .shadow(color: .black.opacity(0.3), radius: 2)
                .frame(width: 44, height: 44)
        }
        .accessibilityLabel(sons.muet ? "Activer le son" : "Couper le son")
    }
}

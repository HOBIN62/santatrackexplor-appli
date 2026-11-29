import SwiftUI
import UIKit
import Combine

/// Feuille des fiches du suivi, en UIKit pour être aussi fluide que le BottomSheetBehavior d'Android :
/// on la tire du doigt (avec l'élan), elle se cale repliée ou dépliée, et la liste défile une fois dépliée.
struct FeuilleFiches: UIViewControllerRepresentable {
    let modele: SuiviModele
    var ouvrirAuDepart = false

    func makeUIViewController(context: Context) -> FeuilleVC {
        FeuilleVC(modele: modele, ouverte: ouvrirAuDepart)
    }
    func updateUIViewController(_ vc: FeuilleVC, context: Context) {}
}

/// Vue racine qui laisse passer les touchers vers la carte en dehors de la feuille.
final class VueTransparente: UIView {
    override func hitTest(_ point: CGPoint, with event: UIEvent?) -> UIView? {
        let v = super.hitTest(point, with: event)
        return v === self ? nil : v
    }
}

private struct TableauVivant: View {
    @ObservedObject var m: SuiviModele
    var body: some View { Tableau(etat: m.etat, maintenant: m.maintenant) }
}

private struct ContenuFiches: View {
    let fiches: [Fiche]
    var body: some View {
        VStack(spacing: 0) {
            ForEach(fiches) { f in
                Separateur()
                switch f {
                case .escale(let e): FicheEscale(escale: e)
                case .fil(let s): FicheFil(entree: s)
                }
            }
            Color.clear.frame(height: 60)
        }
        .frame(maxWidth: .infinity)
    }
}

final class FeuilleVC: UIViewController, UIGestureRecognizerDelegate {
    private let m: SuiviModele
    private var ouverte: Bool
    private let feuille = UIView()
    private let defile = UIScrollView()
    private var tableau: UIHostingController<TableauVivant>!
    private var liste: UIHostingController<ContenuFiches>!
    private let bouton = UIButton(type: .custom)
    private var abonnements = Set<AnyCancellable>()
    private var y: CGFloat = 0                 // position actuelle du haut de la feuille
    private var yDepart: CGFloat = 0
    private var glisseFeuille = false
    private var idsFiches: [String] = []

    private let apercu: CGFloat = 128          // card_stream_height

    init(modele: SuiviModele, ouverte: Bool) {
        self.m = modele
        self.ouverte = ouverte
        super.init(nibName: nil, bundle: nil)
    }
    required init?(coder: NSCoder) { fatalError() }

    override func loadView() { view = VueTransparente() }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .clear

        feuille.backgroundColor = UIColor(red: 0x16 / 255, green: 0xCC / 255, blue: 0x82 / 255, alpha: 1)
        feuille.layer.shadowColor = UIColor.black.cgColor
        feuille.layer.shadowOpacity = 0.3
        feuille.layer.shadowRadius = 4
        feuille.layer.shadowOffset = CGSize(width: 0, height: -1)
        view.addSubview(feuille)

        tableau = UIHostingController(rootView: TableauVivant(m: m))
        tableau.view.backgroundColor = .clear
        if #available(iOS 16.0, *) { tableau.sizingOptions = [.intrinsicContentSize] }
        if #available(iOS 16.4, *) { tableau.safeAreaRegions = [] }
        addChild(tableau)
        feuille.addSubview(tableau.view)
        tableau.didMove(toParent: self)

        defile.showsVerticalScrollIndicator = false
        defile.alwaysBounceVertical = false
        defile.contentInsetAdjustmentBehavior = .never
        defile.decelerationRate = .normal
        feuille.addSubview(defile)

        liste = UIHostingController(rootView: ContenuFiches(fiches: Array(m.fiches.prefix(80))))
        liste.view.backgroundColor = .clear
        if #available(iOS 16.0, *) { liste.sizingOptions = [.intrinsicContentSize] }
        if #available(iOS 16.4, *) { liste.safeAreaRegions = [] }
        addChild(liste)
        defile.addSubview(liste.view)
        liste.didMove(toParent: self)

        for v in [tableau.view!, defile, liste.view!] { v.translatesAutoresizingMaskIntoConstraints = false }
        NSLayoutConstraint.activate([
            tableau.view.topAnchor.constraint(equalTo: feuille.topAnchor),
            tableau.view.leadingAnchor.constraint(equalTo: feuille.leadingAnchor),
            tableau.view.trailingAnchor.constraint(equalTo: feuille.trailingAnchor),
            defile.topAnchor.constraint(equalTo: tableau.view.bottomAnchor),
            defile.leadingAnchor.constraint(equalTo: feuille.leadingAnchor),
            defile.trailingAnchor.constraint(equalTo: feuille.trailingAnchor),
            defile.bottomAnchor.constraint(equalTo: feuille.bottomAnchor),
            liste.view.topAnchor.constraint(equalTo: defile.contentLayoutGuide.topAnchor),
            liste.view.leadingAnchor.constraint(equalTo: defile.contentLayoutGuide.leadingAnchor),
            liste.view.trailingAnchor.constraint(equalTo: defile.contentLayoutGuide.trailingAnchor),
            liste.view.bottomAnchor.constraint(equalTo: defile.contentLayoutGuide.bottomAnchor),
            liste.view.widthAnchor.constraint(equalTo: defile.frameLayoutGuide.widthAnchor),
        ])

        // glisser la feuille, en même temps que le défilement de la liste
        let pan = UIPanGestureRecognizer(target: self, action: #selector(glisser(_:)))
        pan.delegate = self
        feuille.addGestureRecognizer(pan)
        // toucher le tableau de bord : déplier / replier
        tableau.view.addGestureRecognizer(UITapGestureRecognizer(target: self, action: #selector(basculer)))

        // bouton rond vert « Suivre le père Noël »
        bouton.setImage(Img.ui("follow_santa"), for: .normal)
        bouton.backgroundColor = UIColor(red: 0x87 / 255, green: 0xD7 / 255, blue: 0x45 / 255, alpha: 1)
        bouton.layer.cornerRadius = 28
        bouton.layer.shadowColor = UIColor.black.cgColor
        bouton.layer.shadowOpacity = 0.3
        bouton.layer.shadowRadius = 4
        bouton.layer.shadowOffset = CGSize(width: 0, height: 2)
        bouton.accessibilityLabel = "Suivre le père Noël"
        bouton.addTarget(self, action: #selector(suivre), for: .touchUpInside)
        bouton.alpha = 0
        view.addSubview(bouton)

        m.$suivre.receive(on: DispatchQueue.main).sink { [weak self] _ in self?.majBouton(anime: true) }
            .store(in: &abonnements)
        m.$fiches.receive(on: DispatchQueue.main).sink { [weak self] f in self?.majFiches(f) }
            .store(in: &abonnements)
    }

    // MARK: positions

    private var yDeplie: CGFloat { view.safeAreaInsets.top }
    private var yReplie: CGFloat { view.bounds.height - apercu - view.safeAreaInsets.bottom }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        if !glisseFeuille { y = ouverte ? yDeplie : yReplie }
        placer()
    }

    private func placer() {
        let h = view.bounds.height - yDeplie
        feuille.frame = CGRect(x: 0, y: y, width: view.bounds.width, height: h)
        feuille.layer.shadowPath = UIBezierPath(rect: feuille.bounds).cgPath
        bouton.frame = CGRect(x: view.bounds.width - 16 - 56, y: y - 28, width: 56, height: 56)
        defile.isScrollEnabled = ouverte && !glisseFeuille
    }

    private func majBouton(anime: Bool) {
        let a: CGFloat = (!m.suivre && !ouverte) ? 1 : 0
        if anime { UIView.animate(withDuration: 0.2) { self.bouton.alpha = a } } else { bouton.alpha = a }
        bouton.isUserInteractionEnabled = a > 0
    }

    private func majFiches(_ f: [Fiche]) {
        let ids = f.prefix(80).map(\.id)
        guard ids != idsFiches, liste != nil else { return }
        idsFiches = ids
        liste.rootView = ContenuFiches(fiches: Array(f.prefix(80)))
    }

    private func aller(ouverte o: Bool, vitesse: CGFloat = 0) {
        ouverte = o
        let cible = o ? yDeplie : yReplie
        let distance = max(1, abs(cible - y))
        UIView.animate(withDuration: 0.38, delay: 0, usingSpringWithDamping: 0.88,
                       initialSpringVelocity: min(6, abs(vitesse) / distance),
                       options: [.allowUserInteraction, .beginFromCurrentState]) {
            self.y = cible
            self.placer()
        }
        if !o { defile.setContentOffset(.zero, animated: false) }
        majBouton(anime: true)
    }

    // MARK: gestes

    @objc private func basculer() { aller(ouverte: !ouverte) }
    @objc private func suivre() { m.suivre = true }

    func gestureRecognizer(_ g: UIGestureRecognizer, shouldRecognizeSimultaneouslyWith o: UIGestureRecognizer) -> Bool {
        o === defile.panGestureRecognizer
    }

    @objc private func glisser(_ g: UIPanGestureRecognizer) {
        let dy = g.translation(in: view).y
        switch g.state {
        case .began:
            yDepart = y
            // dépliée et liste pas en haut : c'est la liste qui défile
            glisseFeuille = !(ouverte && defile.contentOffset.y > 0)
        case .changed:
            if !glisseFeuille {
                // la liste est revenue en haut et on tire vers le bas : la feuille prend le relais
                if defile.contentOffset.y <= 0 && g.velocity(in: view).y > 0 {
                    glisseFeuille = true
                    yDepart = y - dy
                } else { return }
            }
            var ny = yDepart + dy
            // résistance aux extrémités
            if ny < yDeplie { ny = yDeplie - (yDeplie - ny) * 0.25 }
            if ny > yReplie { ny = yReplie + (ny - yReplie) * 0.25 }
            y = ny
            defile.contentOffset = .zero
            defile.isScrollEnabled = false
            placer()
        case .ended, .cancelled, .failed:
            guard glisseFeuille else { return }
            glisseFeuille = false
            let v = g.velocity(in: view).y
            let o: Bool
            if abs(v) > 500 { o = v < 0 } else { o = y < (yDeplie + yReplie) / 2 }
            aller(ouverte: o, vitesse: v)
        default: break
        }
    }
}

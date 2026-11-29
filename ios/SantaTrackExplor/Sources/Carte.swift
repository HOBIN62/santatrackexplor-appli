import SwiftUI
import Combine
import MapLibre

/// Carte du suivi : MapLibre + OpenFreeMap (comme l'appli Android), père Noël, tracé et escales.
struct CarteSuivi: UIViewRepresentable {
    @ObservedObject var modele: SuiviModele

    /// Même carte que le site (couleurs SantaTrackExplor, tuiles OpenFreeMap)
    static let style = Bundle.main.url(forResource: "carte-style", withExtension: "json")
        ?? URL(string: "https://tiles.openfreemap.org/styles/liberty")!

    func makeCoordinator() -> Coordinateur { Coordinateur(modele: modele) }

    func makeUIView(context: Context) -> MLNMapView {
        let v = MLNMapView(frame: .zero, styleURL: CarteSuivi.style)
        v.delegate = context.coordinator
        v.logoView.isHidden = true
        v.attributionButtonPosition = .bottomLeft
        v.compassView.isHidden = true
        v.isRotateEnabled = false
        v.isPitchEnabled = true      // nécessaire pour incliner la caméra (Santa cam)
        v.minimumZoomLevel = 1
        v.maximumZoomLevel = 14
        if let e = modele.etat {
            v.setCenter(e.position, zoomLevel: 5, animated: false)
        } else {
            v.setCenter(CLLocationCoordinate2D(latitude: 60, longitude: 170), zoomLevel: 2, animated: false)
        }
        let tap = UITapGestureRecognizer(target: context.coordinator, action: #selector(Coordinateur.touche(_:)))
        for g in v.gestureRecognizers ?? [] where g is UITapGestureRecognizer { tap.require(toFail: g) }
        v.addGestureRecognizer(tap)
        context.coordinator.carte = v
        context.coordinator.demarrer()
        context.coordinator.demarrerCadeaux()
        return v
    }

    func updateUIView(_ uiView: MLNMapView, context: Context) {}

    static func dismantleUIView(_ uiView: MLNMapView, coordinator: Coordinateur) { coordinator.arreterCadeaux() }

    final class Coordinateur: NSObject, MLNMapViewDelegate {
        let modele: SuiviModele
        weak var carte: MLNMapView?
        private var abonnements = Set<AnyCancellable>()
        private let pereNoel = MLNPointAnnotation()
        private var vuePN: VuePereNoel?
        private var bulle: MLNPointAnnotation?
        private var styleCharge = false
        private var cleEscales = ""
        private var dernierCentrage = Date.distantPast
        private var phasePrec: EtatPereNoel.Phase?
        private var indexPrec = -1

        init(modele: SuiviModele) { self.modele = modele }

        func demarrer() {
            modele.$etat.compactMap { $0 }.receive(on: DispatchQueue.main)
                .sink { [weak self] e in self?.appliquer(e) }.store(in: &abonnements)
            modele.$suivre.receive(on: DispatchQueue.main)
                .sink { [weak self] s in if s { self?.dernierCentrage = .distantPast; if let e = self?.modele.etat { self?.appliquer(e, force: true) } } }
                .store(in: &abonnements)
        }

        // MARK: style

        func mapView(_ mapView: MLNMapView, didFinishLoading style: MLNStyle) {
            style.setImage(Img.ui("marker_pin"), forName: "pin")
            let escales = MLNShapeSource(identifier: "ste-escales", shape: nil, options: nil)
            style.addSource(escales)
            let trace = MLNShapeSource(identifier: "ste-trace", shape: nil, options: nil)
            style.addSource(trace)
            let prochaine = MLNShapeSource(identifier: "ste-prochaine", shape: nil, options: nil)
            style.addSource(prochaine)

            let ligne = MLNLineStyleLayer(identifier: "ste-trace", source: trace)
            ligne.lineColor = NSExpression(forConstantValue: UIColor(red: 0x10 / 255, green: 0x9F / 255, blue: 0x65 / 255, alpha: 0xAA / 255))
            ligne.lineWidth = NSExpression(forConstantValue: 7)
            ligne.lineCap = NSExpression(forConstantValue: "round")
            ligne.lineJoin = NSExpression(forConstantValue: "round")
            style.addLayer(ligne)

            for (id, src, alpha) in [("ste-escales", escales, 1.0), ("ste-prochaine", prochaine, 0.6)] {
                let c = MLNSymbolStyleLayer(identifier: id, source: src)
                c.iconImageName = NSExpression(forConstantValue: "pin")
                c.iconAnchor = NSExpression(forConstantValue: "bottom")
                c.iconAllowsOverlap = NSExpression(forConstantValue: true)
                c.iconIgnoresPlacement = NSExpression(forConstantValue: true)
                c.iconOpacity = NSExpression(forConstantValue: alpha)
                style.addLayer(c)
            }
            styleCharge = true
            cleEscales = ""
            if let e = modele.etat { appliquer(e, force: true) }
        }

        func mapView(_ mapView: MLNMapView, viewFor annotation: MLNAnnotation) -> MLNAnnotationView? {
            guard annotation === pereNoel else { return nil }
            let v = VuePereNoel(annotation: annotation, reuseIdentifier: "pn")
            vuePN = v
            if let e = modele.etat { v.montrer(e) }
            return v
        }

        func mapView(_ mapView: MLNMapView, annotationCanShowCallout annotation: MLNAnnotation) -> Bool {
            annotation !== pereNoel
        }

        func mapView(_ mapView: MLNMapView, didDeselect annotation: MLNAnnotation) {
            if annotation === bulle { mapView.removeAnnotation(annotation); bulle = nil }
        }

        func mapView(_ mapView: MLNMapView, didSelect annotation: MLNAnnotation) {
            if annotation === pereNoel { mapView.deselectAnnotation(annotation, animated: false); Sons.partage.hoHoHo(); recentrer() }
        }

        // L'utilisateur déplace la carte : on arrête de suivre le père Noël
        func mapView(_ mapView: MLNMapView, regionWillChangeWith reason: MLNCameraChangeReason, animated: Bool) {
            let gestes: MLNCameraChangeReason = [.gesturePan, .gesturePinch, .gestureZoomIn, .gestureZoomOut,
                                                 .gestureOneFingerZoom, .gestureRotate, .gestureTilt]
            if !reason.intersection(gestes).isEmpty, modele.suivre {
                DispatchQueue.main.async { self.modele.suivre = false }
            }
        }

        private func recentrer() {
            modele.suivre = true
        }

        @objc func touche(_ g: UITapGestureRecognizer) {
            guard let carte = carte, styleCharge else { return }
            let p = g.location(in: carte)
            let zone = CGRect(x: p.x - 14, y: p.y - 36, width: 28, height: 40)
            guard let f = carte.visibleFeatures(in: zone, styleLayerIdentifiers: ["ste-escales"]).first,
                  let ville = f.attribute(forKey: "ville") as? String else { return }
            if let b = bulle { carte.removeAnnotation(b) }
            let b = MLNPointAnnotation()
            b.coordinate = f.coordinate
            b.title = ville
            b.subtitle = f.attribute(forKey: "info") as? String
            bulle = b
            carte.addAnnotation(b)
            carte.selectAnnotation(b, animated: true, completionHandler: nil)
        }

        func mapView(_ mapView: MLNMapView, imageFor annotation: MLNAnnotation) -> MLNAnnotationImage? {
            guard annotation === bulle else { return nil }
            if let i = mapView.dequeueReusableAnnotationImage(withIdentifier: "vide") { return i }
            UIGraphicsBeginImageContextWithOptions(CGSize(width: 2, height: 30), false, 0)
            let img = UIGraphicsGetImageFromCurrentImageContext() ?? UIImage()
            UIGraphicsEndImageContext()
            return MLNAnnotationImage(image: img, reuseIdentifier: "vide")
        }

        // MARK: mise à jour

        func appliquer(_ e: EtatPereNoel, force: Bool = false) {
            guard let carte = carte else { return }
            if carte.annotations?.contains(where: { $0 === pereNoel }) != true {
                pereNoel.coordinate = e.position
                carte.addAnnotation(pereNoel)
            }
            vuePN?.orienter(e, cameraCap: carte.direction)

            guard styleCharge, let style = carte.style else { return }
            let it = Itineraire.partage
            // escales déjà visitées
            let derniere = e.phase == .escale || e.phase == .fini ? e.indexCible : e.indexCible - 1
            let cle = "\(derniere)"
            if cle != cleEscales || force {
                cleEscales = cle
                var pts: [MLNPointFeature] = []
                // l'escale 0 est le pôle Nord : son repère est affiché dès le départ, comme sur Android
                if derniere >= 0, !it.escales.isEmpty {
                    for i in 0...derniere where i < it.escales.count {
                        let x = it.escales[i]
                        let f = MLNPointFeature()
                        f.coordinate = x.coord
                        f.attributes = ["ville": x.ville + (x.region.isEmpty ? "" : ", " + x.region),
                                        "info": i == 0 ? "Départ : " + Format.heure(x.depart) : "Arrivée : " + Format.heure(x.arrivee)]
                        pts.append(f)
                    }
                }
                (style.source(withIdentifier: "ste-escales") as? MLNShapeSource)?.shape = MLNShapeCollectionFeature(shapes: pts)
            }
            // tracé du trajet en cours et prochaine escale
            let trace = style.source(withIdentifier: "ste-trace") as? MLNShapeSource
            let prochaine = style.source(withIdentifier: "ste-prochaine") as? MLNShapeSource
            if e.phase == .vol, e.indexCible >= 1 {
                var coords = Geo.arc(it.escales[e.indexCible - 1].coord, e.position, 24)
                trace?.shape = MLNPolylineFeature(coordinates: &coords, count: UInt(coords.count))
                let f = MLNPointFeature(); f.coordinate = e.cible.coord
                prochaine?.shape = f
            } else {
                trace?.shape = nil
                prochaine?.shape = nil
            }

            // caméra « Santa cam » (followsanta/ de l'appli Android)
            if modele.suivre { santaCam(e, force: force) }
            vuePN?.orienter(e, cameraCap: carte.direction)
        }

        // MARK: Santa cam

        private enum Etape { case large, rattrapage, defilement }
        private let ordre: [Etape] = [.large, .rattrapage, .defilement, .rattrapage, .defilement]
        private var etape = 0
        private var finEtape = Date.distantPast
        private var departVu = false, arriveeVue = false
        private var enCadrage = false
        /// Phase « scroll » de MoveAroundSanta : la caméra colle au traîneau à chaque image.
        private var defilement = false

        /// Position du père Noël dans `secondes` secondes réelles (tient compte de la vitesse admin).
        private func future(_ secondes: Double) -> CLLocationCoordinate2D? {
            let dt = Int64(secondes * 1000 * (Horloge.actif ? Horloge.vitesse : 1))
            return Itineraire.partage.etat(Horloge.maintenant() + dt)?.position
        }

        private func camera(_ c: CLLocationCoordinate2D, zoom: Double, tilt: Double, cap: Double) -> MLNMapCamera {
            guard let carte = carte else { return MLNMapCamera() }
            let alt = MLNAltitudeForZoomLevel(zoom, CGFloat(tilt), c.latitude, carte.bounds.size)
            return MLNMapCamera(lookingAtCenter: c, altitude: alt, pitch: CGFloat(tilt), heading: cap)
        }

        private func aller(_ cam: MLNMapCamera, _ duree: Double, lineaire: Bool = false) {
            carte?.setCamera(cam, withDuration: duree,
                             animationTimingFunction: CAMediaTimingFunction(name: lineaire ? .linear : .easeInEaseOut))
        }

        private func santaCam(_ e: EtatPereNoel, force: Bool) {
            guard let carte = carte else { return }
            let changement = e.phase != phasePrec || e.indexCible != indexPrec
            if changement {
                switch e.phase {
                case .vol: Sons.partage.hoHoHo(); Sons.partage.demarrerGrelots()
                case .escale: Sons.partage.arreterGrelots(); if phasePrec == .vol { Sons.partage.hoHoHo() }
                default: Sons.partage.arreterGrelots()
                }
                phasePrec = e.phase; indexPrec = e.indexCible
                departVu = false; arriveeVue = false; etape = 0; finEtape = .distantPast
            }
            let maintenant = Date()
            switch e.phase {
            case .escale:
                defilement = false
                // AtLocation : vue penchée, zoom 11-13 (Google) = 10-12 ici, cap ± 45°
                if changement || force {
                    let cap = (carte.direction + Double.random(in: -45...45) + 360).truncatingRemainder(dividingBy: 360)
                    aller(camera(e.position, zoom: Double.random(in: 10...12), tilt: Double.random(in: 37.5...45), cap: cap), 2)
                    finEtape = maintenant.addingTimeInterval(2.2)
                }
            case .vol:
                let it = Itineraire.partage
                let ecoule = Double(Horloge.maintenant() - it.escales[max(0, e.indexCible - 1)].depart) / 1000 / (Horloge.actif ? Horloge.vitesse : 1)
                let reste = Double(e.rebours) / 1000 / (Horloge.actif ? Horloge.vitesse : 1)
                if ecoule < 10 || reste < 15 {
                    // CurrentPathAnimation : cadrer le père Noël et sa destination
                    if maintenant >= finEtape || force {
                        let cible = future(2) ?? e.position
                        let nord = max(cible.latitude, e.cible.lat), sud = min(cible.latitude, e.cible.lat)
                        var o = cible.longitude, est = e.cible.lng
                        if est - o > 180 { est -= 360 } else if o - est > 180 { o -= 360 }
                        let limites = MLNCoordinateBounds(sw: CLLocationCoordinate2D(latitude: sud, longitude: min(o, est)),
                                                          ne: CLLocationCoordinate2D(latitude: nord, longitude: max(o, est)))
                        let cam = carte.cameraThatFitsCoordinateBounds(limites, edgePadding: UIEdgeInsets(top: 90, left: 50, bottom: 50, right: 50))
                        cam.heading = 0
                        aller(cam, 2)
                        finEtape = maintenant.addingTimeInterval(2)
                    }
                    etape = 0
                    defilement = false
                    return
                }
                // MoveAroundSanta : grand mouvement, rattrapage, défilement
                if maintenant >= finEtape || force {
                    switch ordre[etape] {
                    case .large:
                        let c = future(10) ?? e.position
                        aller(camera(c, zoom: Double.random(in: 6.8...9), tilt: Double.random(in: 0...40),
                                     cap: Double.random(in: 0...306)), 10)
                        finEtape = maintenant.addingTimeInterval(10)
                    case .rattrapage:
                        let cam = carte.camera
                        cam.centerCoordinate = future(5) ?? e.position
                        aller(cam, 5)
                        finEtape = maintenant.addingTimeInterval(5)
                    case .defilement:
                        finEtape = maintenant.addingTimeInterval(5)
                    }
                    etape = (etape + 1) % ordre.count
                }
                defilement = ordre[(etape + ordre.count - 1) % ordre.count] == .defilement && maintenant < finEtape
            case .avant, .fini:
                defilement = false
                if changement || force {
                    aller(camera(e.position, zoom: 3, tilt: 0, cap: 0), 2)
                }
            }
        }

        func mapViewRegionIsChanging(_ mapView: MLNMapView) {
            if let e = modele.etat { vuePN?.orienter(e, cameraCap: mapView.direction) }
        }

        // MARK: cadeaux lancés pendant les escales (PresentMarker)

        private var lien: CADisplayLink?
        private var cadeaux: [Cadeau] = []

        func demarrerCadeaux() {
            guard lien == nil, let carte = carte else { return }
            let couleurs = ["blue", "purple", "yellow", "red", "green"]
            cadeaux = couleurs.map { Cadeau(couleur: $0, carte: carte) }
            let l = CADisplayLink(target: self, selector: #selector(image(_:)))
            l.preferredFramesPerSecond = 60
            l.add(to: .main, forMode: .common)
            lien = l
        }

        func arreterCadeaux() { Sons.partage.arreterGrelots(); lien?.invalidate(); lien = nil; cadeaux.forEach { $0.vue.removeFromSuperview() } }

        @objc private func image(_ l: CADisplayLink) {
            guard let carte = carte, let e = Itineraire.partage.etat(Horloge.maintenant()) else { return }
            if pereNoel.coordinate.latitude != e.position.latitude || pereNoel.coordinate.longitude != e.position.longitude {
                pereNoel.coordinate = e.position
            }
            if modele.suivre && defilement && e.phase == .vol {
                carte.setCenter(e.position, animated: false)
            }
            // comme SantaMarker : en vol (thread de mouvement) et en escale (thread d'animation)
            let actif = (e.phase == .escale || e.phase == .vol) && (modele.suivre || carte.zoomLevel > 7.7)
            for c in cadeaux { c.pas(actif: actif, depuis: e.position) }
        }
    }
}

/// Un cadeau qui part du père Noël vers un point de l'écran puis s'efface (PresentMarker).
final class Cadeau {
    let vue = UIImageView()
    private weak var carte: MLNMapView?
    private let couleur: String
    private var image = -Int.random(in: 0...500)       // attente avant le premier départ
    private var duree = 0
    private var depart = CLLocationCoordinate2D(), arrivee = CLLocationCoordinate2D()

    init(couleur: String, carte: MLNMapView) {
        self.couleur = couleur
        self.carte = carte
        vue.frame = CGRect(x: 0, y: 0, width: 21, height: 21)
        vue.isHidden = true
        vue.isUserInteractionEnabled = false
        carte.addSubview(vue)
    }

    func pas(actif: Bool, depuis: CLLocationCoordinate2D) {
        guard let carte = carte else { return }
        if !actif { vue.isHidden = true; if image >= 0 { image = -Int.random(in: 0...275) }; return }
        image += 1
        if image < 0 { return }
        if image == 0 {
            let p = CGPoint(x: CGFloat.random(in: 0...carte.bounds.width), y: CGFloat.random(in: 0...carte.bounds.height))
            depart = depuis
            arrivee = carte.convert(p, toCoordinateFrom: carte)
            duree = Int.random(in: 175...275)
            vue.image = Img.ui("\(couleur)_100")
            vue.isHidden = false
        }
        let f = min(1, Double(image) / Double(duree))
        let c = CLLocationCoordinate2D(latitude: depart.latitude + (arrivee.latitude - depart.latitude) * f,
                                       longitude: depart.longitude + (arrivee.longitude - depart.longitude) * f)
        vue.center = carte.convert(c, toPointTo: carte)
        if image >= duree {
            let k = (image - duree) / 4
            if k < 3 {
                vue.image = Img.ui("\(couleur)_\([75, 50, 25][k])")
            } else {
                vue.isHidden = true
                image = -Int.random(in: 0...275)
            }
        }
    }
}

/// Le père Noël sur la carte : traîneau orienté en vol, cadeaux animés en escale.
final class VuePereNoel: MLNAnnotationView {
    private let image = UIImageView()
    private var timer: Timer?
    private var frame8 = 0
    private var enEscale = false
    private var dir = -1

    override init(annotation: MLNAnnotation?, reuseIdentifier: String?) {
        super.init(annotation: annotation, reuseIdentifier: reuseIdentifier)
        frame = CGRect(x: 0, y: 0, width: 75, height: 72)
        image.frame = bounds
        image.contentMode = .scaleAspectFit
        addSubview(image)
        isUserInteractionEnabled = true
    }

    required init?(coder: NSCoder) { fatalError() }

    func montrer(_ e: EtatPereNoel) { orienter(e, cameraCap: 0) }

    /// Comme SantaMarker.setMovingIcon : l'icône dépend du cap moins l'orientation de la caméra.
    func orienter(_ e: EtatPereNoel, cameraCap: Double) {
        if e.phase == .escale {
            if !enEscale {
                enEscale = true
                centerOffset = CGVector(dx: 0, dy: -36)          // ancré en bas, comme sur Android
                timer?.invalidate()
                timer = Timer.scheduledTimer(withTimeInterval: 0.15, repeats: true) { [weak self] _ in
                    guard let s = self else { return }
                    s.frame8 = (s.frame8 + 1) % 8
                    s.image.image = Img.ui("marker_santa_presents\(s.frame8 + 1)")
                }
                image.image = Img.ui("marker_santa_presents1")
                dir = -1
            }
        } else {
            if enEscale { enEscale = false; timer?.invalidate(); timer = nil; centerOffset = .zero }
            let dirs = ["n", "ne", "e", "se", "s", "sw", "w", "nw"]
            let angle = e.phase == .vol ? (e.cap - cameraCap + 720).truncatingRemainder(dividingBy: 360) : 180
            let d = Int((angle / 360 * 8).rounded()) % 8
            if d != dir { dir = d; image.image = Img.ui("santa_" + dirs[d]) }
        }
    }

    deinit { timer?.invalidate() }
}

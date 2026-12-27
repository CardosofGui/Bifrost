import AppKit
func draw(_ px: Int) -> Data {
    let rep = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: px, pixelsHigh: px, bitsPerSample: 8, samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0)!
    let g = NSGraphicsContext(bitmapImageRep: rep)!; NSGraphicsContext.current = g
    let c = g.cgContext; c.scaleBy(x: CGFloat(px)/1024, y: CGFloat(px)/1024)
    func col(_ h: Int) -> CGColor { CGColor(srgbRed: CGFloat(h>>16&255)/255, green: CGFloat(h>>8&255)/255, blue: CGFloat(h&255)/255, alpha: 1) }
    let tile = CGPath(roundedRect: CGRect(x: 100, y: 100, width: 824, height: 824), cornerWidth: 186, cornerHeight: 186, transform: nil)
    c.addPath(tile); c.clip()
    c.drawLinearGradient(CGGradient(colorsSpace: CGColorSpace(name: CGColorSpace.sRGB)!, colors: [col(0x534583), col(0x191825)] as CFArray, locations: [0, 1])!, start: CGPoint(x: 512, y: 924), end: CGPoint(x: 512, y: 100), options: [])
    c.setLineCap(.round); c.setLineWidth(62)
    for (r, h) in [(270, 0xBEAEFF), (172, 0x9681CD), (74, 0x79E9CD)] {
        c.setStrokeColor(col(h)); c.beginPath()
        c.addArc(center: CGPoint(x: 512, y: 400), radius: CGFloat(r), startAngle: .pi, endAngle: 0, clockwise: true); c.strokePath()
    }
    return rep.representation(using: .png, properties: [:])!
}
let d = CommandLine.arguments[1]
for s in [16, 32, 128, 256, 512] { for k in [1, 2] { try! draw(s*k).write(to: URL(fileURLWithPath: "\(d)/icon_\(s)x\(s)\(k == 2 ? "@2x" : "").png")) } }

import AppKit

func color(_ r: CGFloat, _ g: CGFloat, _ b: CGFloat) -> CGColor {
    CGColor(srgbRed: r / 255, green: g / 255, blue: b / 255, alpha: 1)
}

func gradient(_ stops: [CGColor]) -> CGGradient {
    CGGradient(colorsSpace: CGColorSpace(name: CGColorSpace.sRGB)!, colors: stops as CFArray, locations: nil)!
}

func icon(_ pixels: Int) throws -> Data {
    let context = CGContext(data: nil, width: pixels, height: pixels, bitsPerComponent: 8,
                            bytesPerRow: pixels * 4, space: CGColorSpace(name: CGColorSpace.sRGB)!,
                            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)!
    let ratio = CGFloat(pixels) / 1024
    context.scaleBy(x: ratio, y: ratio)
    let tile = CGPath(roundedRect: CGRect(x: 100,y: 100,width: 824,height: 824),
                      cornerWidth: 185, cornerHeight: 185, transform: nil)
    context.saveGState()
    context.setShadow(offset: CGSize(width: 0,height: -12 * ratio), blur: 22 * ratio,
                      color: CGColor(gray: 0,alpha: 0.27))
    context.addPath(tile)
    context.fillPath()
    context.restoreGState()
    context.addPath(tile)
    context.clip()
    context.drawLinearGradient(gradient([color(52,164,255),color(0,76,174),color(3,27,94)]),
                               start: CGPoint(x: 300,y: 924),end: CGPoint(x: 620,y: 360),
                               options: [.drawsAfterEndLocation,.drawsBeforeStartLocation])
    context.saveGState()
    context.clip(to: CGRect(x: 100,y: 100,width: 824,height: 298))
    context.drawLinearGradient(gradient([color(150,200,246),color(255,249,232)]),
                               start: CGPoint(x: 0,y: 398),end: CGPoint(x: 0,y: 100),options: [])
    context.restoreGState()
    context.setShadow(offset: CGSize(width: 38 * ratio,height: -26 * ratio),blur: 36 * ratio,
                      color: CGColor(gray: 0.05,alpha: 0.5))
    let orb = CGRect(x: 170,y: 172,width: 642,height: 642)
    context.fillEllipse(in: orb)
    context.setShadow(offset: .zero,blur: 0,color: nil)
    context.addEllipse(in: orb)
    context.clip()
    context.drawRadialGradient(gradient([color(255,255,243),color(255,234,164),color(240,174,67),
                                         color(159,82,24),color(255,214,126)]),
                               startCenter: CGPoint(x: 335,y: 680),startRadius: 9,
                               endCenter: CGPoint(x: 443,y: 564),endRadius: 420,
                               options: [.drawsBeforeStartLocation,.drawsAfterEndLocation])
    let bitmap = NSBitmapImageRep(cgImage: context.makeImage()!)
    guard let data = bitmap.representation(using: .png, properties: [:]) else {
        throw CocoaError(.fileWriteUnknown)
    }
    return data
}

let folder = URL(fileURLWithPath: CommandLine.arguments[1])
for side in [16,32,128,256,512] {
    for density in [1,2] {
        let suffix = density == 1 ? "" : "@2x"
        let name = "icon_\(side)x\(side)\(suffix).png"
        try icon(side * density).write(to: folder.appendingPathComponent(name))
    }
}

"""Synthetic sprite controls. No source assets or generated outputs are edited."""
from pathlib import Path
import tempfile
import unittest
from PIL import Image, ImageDraw
from downscale import downscale_image
from grid_inputs import validate_png
from slice_icons import extract_icons
from slice_stages import crop_sprites
from slice_tiles import extract_tiles


class SpriteInputTests(unittest.TestCase):
    def setUp(self):
        self.root = Path(self.enterContext(tempfile.TemporaryDirectory(prefix='spices-sprite-control-')))
        self.out = self.root/'out'

    def test_downscale_rejects_bad_parameters_and_lost_alpha_before_any_write(self):
        raw = Image.new('RGBA',(9,9))
        raw.putpixel((0,0),(255,0,0,255)); raw.putpixel((8,8),(255,0,0,255))
        target = self.out/'tiny.png'
        for size,coverage in ((2,128), (16,0), (16,-1), (16,256)):
            with self.assertRaises(ValueError): downscale_image(raw,target,size,coverage)
        with self.assertRaisesRegex(ValueError,'No visible pixels after sampling'):
            downscale_image(raw,target,3,128)
        self.assertFalse(self.out.exists())
        downscale_image(Image.new('RGBA',(6,6),(255,0,0,255)),target,3,128)
        validate_png(target,(3,3))

    def test_icon_duplicate_names_fail_before_writing_even_replace(self):
        sheet = Image.new('RGBA',(64,32),(25,110,92,255))
        with self.assertRaisesRegex(ValueError,'Duplicate texture output'):
            extract_icons(sheet,self.out,['pepper','pepper'],replace=True)
        self.assertFalse(self.out.exists())
        extract_icons(sheet,self.out,['pepper','-','garlic'])
        with self.assertRaises(FileExistsError): extract_icons(sheet,self.out,['chilli','pepper'])
        self.assertFalse((self.out/'chilli.png').exists())
        extract_icons(sheet,self.out,['pepper','garlic'],replace=True)
        validate_png(self.out/'pepper.png',(16,16))

    def test_tile_invalid_dimensions_sizes_and_target_collisions_are_not_partial(self):
        sheet = Image.new('RGBA',(64,32),(180,88,38,255))
        for source, kwargs in ((sheet,{'size':0}), (sheet,{'rows':0}), (sheet,{'rows':33}), (Image.new('RGBA',(3,32)),{})):
            with self.assertRaises(ValueError): extract_tiles(source,self.out,['sauce'],**kwargs)
            self.assertFalse(self.out.exists())
        with self.assertRaisesRegex(ValueError,'Duplicate texture output'):
            extract_tiles(sheet,self.out,['sauce'],flow_dir=self.out)
        with self.assertRaisesRegex(ValueError,'Duplicate texture output'):
            extract_tiles(sheet,self.out,['sauce_still','sauce_flow'],flow_dir=self.out)
        self.assertFalse(self.out.exists())
        extract_tiles(sheet,self.out,['sauce_still'],flow_dir=self.out)
        validate_png(self.out/'sauce_still.png',(16,16))
        validate_png(self.out/'sauce_flow.png',(32,32))

    def test_crop_stages_keep_one_scale_and_bottom_row(self):
        sheet = Image.new('RGBA',(256,128))
        draw = ImageDraw.Draw(sheet)
        for i in range(8):
            x,y = i%4*64, i//4*64
            height = 16 if i%2 == 0 else 48
            draw.rectangle((x+16,y+63-height,x+47,y+62),fill=(46,170,40,255))
        short,tall,*_ = [im.getbbox() for im in crop_sprites(sheet)]
        self.assertEqual(15,short[3]); self.assertEqual(15,tall[3])
        self.assertEqual(short[2]-short[0],tall[2]-tall[0])
        self.assertGreater(tall[3]-tall[1],2*(short[3]-short[1]))

    def test_native_texture_needs_decodable_png_not_just_a_valid_header(self):
        path = self.root/'target.png'
        image = Image.new('RGB',(16,16),'green')
        image.save(path,format='PNG')
        validate_png(path,(16,16))
        good = path.read_bytes(); path.write_bytes(good[:good.index(b'IDAT')+6])
        with self.assertRaises(OSError): validate_png(path,(16,16))
        image.save(path,format='JPEG')
        with self.assertRaisesRegex(ValueError,'Expected native PNG'): validate_png(path,(16,16))

import os
from pathlib import Path
import runpy
import tempfile
import unittest

SCRIPT = Path(os.environ.get('BOOTSTRAP_UNDER_TEST', Path(__file__).with_name('bootstrap-wrapper.py')))


class WrapperPropertiesTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        wrapper = self.root / 'gradle/wrapper'
        wrapper.mkdir(parents=True)
        self.props = wrapper / 'gradle-wrapper.properties'
        self.jar = wrapper / 'gradle-wrapper.jar'
        self.bootstrap = self.root / 'gradle/bootstrap-wrapper.py'
        self.bootstrap.write_bytes(SCRIPT.read_bytes())
        self.module = runpy.run_path(str(self.bootstrap))

    def valid(self, version='8.8'):
        pin = self.module['DISTRIBUTIONS'][version]
        return f'distributionUrl=https\\://services.gradle.org/distributions/gradle-{version}-bin.zip\ndistributionSha256Sum={pin}\n'

    def test_both_checked_in_url_encodings(self):
        for version in ('8.8', '8.5'):
            for text in (self.valid(version), self.valid(version).replace('\\:', ':')):
                self.props.write_text(text, encoding='ascii')
                self.assertEqual(version, self.module['pinned_version'](self.props))

    def test_reject_overrides_before_using_or_restoring_a_wrapper(self):
        for present in (False, True):
            if present:
                self.jar.write_bytes(b'existing evidence')
            for override in (self.valid('8.5'), ' distributionUrl : https://example.invalid/override.zip\n',
                             r'distribution\u0055rl=https://example.invalid/override.zip'+'\n',
                             'net\\\nworkTimeout=1\n', 'distributionSha256Sum='+64*'0'+'\n'):
                with self.subTest(present=present, override=override):
                    self.props.write_text(self.valid()+override, encoding='ascii')
                    with self.assertRaisesRegex(RuntimeError, 'property'):
                        self.module['main']()
                    if present:
                        self.assertEqual(b'existing evidence', self.jar.read_bytes())
                    else:
                        self.assertFalse(self.jar.exists())


if __name__ == '__main__':
    unittest.main()

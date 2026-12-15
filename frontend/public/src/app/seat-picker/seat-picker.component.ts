import {Component, ElementRef, EventEmitter, HostListener, Input, OnChanges, Output, ViewChild} from '@angular/core';
import {DomSanitizer, SafeResourceUrl} from '@angular/platform-browser';
import {parsePickerUrl, parseSeatSelection, SelectedSeat} from '../model/seat-selection';

/**
 * The seat picker of the seating provider, in a frame. The picker posts the chosen seats to the page
 * (see parseSeatSelection); the page accepts only the messages of the frame, from the origin of the picker.
 */
@Component({
  selector: 'app-seat-picker',
  templateUrl: './seat-picker.component.html',
  styleUrls: ['./seat-picker.component.scss']
})
export class SeatPickerComponent implements OnChanges {

  @Input()
  pickerUrl: string;

  // how many tickets can be bought in each category on sale, by category id
  @Input()
  maxSeatsByCategory: Map<number, number> = new Map();

  @Output()
  seatsSelected = new EventEmitter<SelectedSeat[]>();

  @ViewChild('pickerFrame')
  pickerFrame: ElementRef<HTMLIFrameElement>;

  safePickerUrl: SafeResourceUrl | null = null;
  private pickerHref: string | null = null;
  private pickerOrigin: string | null = null;

  constructor(private sanitizer: DomSanitizer) { }

  ngOnChanges(): void {
    const url = parsePickerUrl(this.pickerUrl);
    if (url == null) {
      this.safePickerUrl = null;
      this.pickerHref = null;
      this.pickerOrigin = null;
    } else if (url.href !== this.pickerHref) {
      // the address has been checked by parsePickerUrl: https, or http on the local machine
      this.safePickerUrl = this.sanitizer.bypassSecurityTrustResourceUrl(url.href);
      this.pickerHref = url.href;
      this.pickerOrigin = url.origin;
    }
  }

  @HostListener('window:message', ['$event'])
  onMessage(message: MessageEvent): void {
    if (this.pickerOrigin == null || message.origin !== this.pickerOrigin) {
      return;
    }
    if (this.pickerFrame == null || message.source !== this.pickerFrame.nativeElement.contentWindow) {
      return;
    }
    const seats = parseSeatSelection(message.data, this.maxSeatsByCategory);
    if (seats != null) {
      this.seatsSelected.emit(seats);
    }
  }
}
